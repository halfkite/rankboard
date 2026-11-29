package cn.bamgdam.rankboard;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.UUID;
import java.util.function.Function;

/** Resolves the GameProfile -> NameAndId transition from the running server,
 * rather than linking a family JAR to a single Minecraft point release. */
final class PlayerDirectoryBridge {
    private PlayerDirectoryBridge() { }

    private static final ClassValue<EntryTarget> WHITELIST = new ClassValue<>() {
        @Override
        protected EntryTarget computeValue(Class<?> type) {
            return entryTarget(type, boolean.class, "isAllowed", "isWhiteListed", "method_14653");
        }
    };
    private static final ClassValue<EntryTarget> ADD = new ClassValue<>() {
        @Override
        protected EntryTarget computeValue(Class<?> type) {
            return entryTarget(type, void.class, "add", "method_14508");
        }
    };
    private static final ClassValue<MethodHandle> SAVE = new ClassValue<>() {
        @Override
        protected MethodHandle computeValue(Class<?> type) {
            return zeroArg(type, "save", "method_14518");
        }
    };
    private static final ClassValue<MethodHandle> SERVICES_CACHE = new ClassValue<>() {
        @Override
        protected MethodHandle computeValue(Class<?> servicesClass) {
            return zeroArg(servicesClass, "nameToIdCache", "comp_4407");
        }
    };
    private static final ClassValue<Function<Object, Object>> CACHE_ACCESSOR = new ClassValue<>() {
        @Override
        protected Function<Object, Object> computeValue(Class<?> serverClass) {
            MethodHandle legacy = findZeroArg(serverClass, "getUserCache", "getProfileCache", "method_3793");
            if (legacy != null) return server -> invoke(legacy, server);
            MethodHandle getServices = zeroArg(serverClass, "getApiServices", "services", "method_73550");
            return server -> {
                Object services = invoke(getServices, server);
                return invoke(SERVICES_CACHE.get(services.getClass()), services);
            };
        }
    };

    static boolean isAllowed(Object whitelist, UUID uuid, String name) {
        EntryTarget target = WHITELIST.get(whitelist.getClass());
        return (boolean) invoke(target.method(), whitelist, target.entry(uuid, name));
    }

    static void cache(Object server, UUID uuid, String name) {
        Object cache = cacheOf(server);
        EntryTarget target = ADD.get(cache.getClass());
        invoke(target.method(), cache, target.entry(uuid, name));
        save(cache);
    }

    static void saveCache(Object server) { save(cacheOf(server)); }

    private static void save(Object cache) { invoke(SAVE.get(cache.getClass()), cache); }

    private static Object cacheOf(Object server) {
        return CACHE_ACCESSOR.get(server.getClass()).apply(server);
    }

    private record EntryTarget(MethodHandle method, MethodHandle constructor) {
        Object entry(UUID uuid, String name) {
            try {
                return constructor.invoke(uuid, name);
            } catch (Throwable throwable) {
                throw new IllegalStateException("Could not create Minecraft player directory entry", throwable);
            }
        }
    }

    private static EntryTarget entryTarget(Class<?> type, Class<?> result, String... names) {
        MethodHandles.Lookup lookup = MethodHandles.lookup();
        for (Method method : type.getMethods()) {
            if (!Modifier.isStatic(method.getModifiers()) && !method.isBridge()
                    && method.getParameterCount() == 1 && method.getReturnType() == result
                    && Arrays.asList(names).contains(method.getName())) {
                try {
                    Constructor<?> constructor = method.getParameterTypes()[0].getConstructor(UUID.class, String.class);
                    method.trySetAccessible();
                    constructor.trySetAccessible();
                    return new EntryTarget(lookup.unreflect(method), lookup.unreflectConstructor(constructor));
                } catch (ReflectiveOperationException ignored) { }
            }
        }
        throw new IllegalStateException("Unsupported Minecraft player directory API: " + type.getName());
    }

    private static MethodHandle zeroArg(Class<?> type, String... names) {
        MethodHandle method = findZeroArg(type, names);
        if (method == null) throw new IllegalStateException("Missing Minecraft directory method on " + type.getName());
        return method;
    }

    private static MethodHandle findZeroArg(Class<?> type, String... names) {
        MethodHandles.Lookup lookup = MethodHandles.lookup();
        for (String name : names) {
            try {
                Method method = type.getMethod(name);
                if (Modifier.isStatic(method.getModifiers())) continue;
                method.trySetAccessible();
                return lookup.unreflect(method);
            } catch (ReflectiveOperationException ignored) { }
        }
        return null;
    }

    private static Object invoke(MethodHandle method, Object target, Object... arguments) {
        try {
            return arguments.length == 0 ? method.invoke(target) : method.invoke(target, arguments[0]);
        } catch (Throwable throwable) {
            throw new IllegalStateException("Could not invoke Minecraft player directory API: " + method, throwable);
        }
    }
}
