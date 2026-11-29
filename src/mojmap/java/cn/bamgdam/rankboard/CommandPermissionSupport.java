package cn.bamgdam.rankboard;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/** Checks operator level without linking to the legacy or permission-set API. */
final class CommandPermissionSupport {
    private static final ClassValue<Checker> CHECKERS = new ClassValue<>() {
        @Override
        protected Checker computeValue(Class<?> sourceClass) {
            return resolveChecker(sourceClass);
        }
    };

    private CommandPermissionSupport() {}

    static boolean has(Object source, int level) {
        return CHECKERS.get(source.getClass()).has(source, level);
    }

    @FunctionalInterface
    private interface Checker {
        boolean has(Object source, int level);
    }

    private static Checker resolveChecker(Class<?> sourceClass) {
        MethodHandles.Lookup lookup = MethodHandles.lookup();
        for (Method method : sourceClass.getMethods()) {
            if (method.getParameterCount() != 1 || method.getParameterTypes()[0] != int.class
                    || method.getReturnType() != boolean.class
                    || !(method.getName().equals("hasPermission") || method.getName().equals("hasPermissionLevel"))) continue;
            try {
                MethodHandle handle = lookup.unreflect(method);
                return (source, level) -> {
                    try {
                        return (boolean) handle.invoke(source, level);
                    } catch (Throwable throwable) {
                        throw new IllegalStateException("Could not check Minecraft command permission level", throwable);
                    }
                };
            } catch (IllegalAccessException exception) {
                throw new IllegalStateException("Could not bind Minecraft command permission level", exception);
            }
        }

        Method getPermissions = null;
        for (Method method : sourceClass.getMethods()) {
            if (method.getParameterCount() != 0 || method.getReturnType() == void.class
                    || !(method.getName().equals("permissions") || method.getName().equals("getPermissions"))) continue;
            getPermissions = method;
            break;
        }
        if (getPermissions == null) throw new IllegalStateException("Could not find Minecraft command permissions");

        Class<?> apiType = getPermissions.getReturnType();
        Method hasPermission = null;
        // PermissionSet.ALL/NONE can be hidden lambda classes. Invoke the
        // public accessor's declared API, never a lambda implementation method.
        for (Method method : apiType.getMethods()) {
            if (!method.getName().equals("hasPermission") || method.getParameterCount() != 1
                    || method.getReturnType() != boolean.class) continue;
            if (method.getDeclaringClass().isInterface() && Modifier.isPublic(method.getDeclaringClass().getModifiers())) {
                hasPermission = method;
                break;
            }
            if (hasPermission == null) hasPermission = method;
        }
        if (hasPermission == null) throw new IllegalStateException("Could not find Minecraft permission-set check");

        Class<?> permissionType = hasPermission.getParameterTypes()[0];
        LevelFactory levelFactory = resolveLevelFactory(permissionType, sourceClass.getClassLoader());
        Object[] cachedLevels = new Object[5];
        for (int i = 0; i < cachedLevels.length; i++) {
            cachedLevels[i] = levelFactory.create(i);
        }

        try {
            MethodHandle getPermsHandle = lookup.unreflect(getPermissions);
            MethodHandle hasPermHandle = lookup.unreflect(hasPermission);
            return (source, level) -> {
                try {
                    Object permissions = getPermsHandle.invoke(source);
                    if (permissions == null) throw new IllegalStateException("Could not read Minecraft permission set");
                    Object permission = level >= 0 && level < cachedLevels.length
                            ? cachedLevels[level]
                            : levelFactory.create(level);
                    return (boolean) hasPermHandle.invoke(permissions, permission);
                } catch (RuntimeException exception) {
                    throw exception;
                } catch (Throwable throwable) {
                    throw new IllegalStateException("Could not check Minecraft permission set", throwable);
                }
            };
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException("Could not bind Minecraft permission set", exception);
        }
    }

    private record LevelFactory(MethodHandle factory, MethodHandle ctor) {
        Object create(int level) {
            try {
                return ctor.invoke(factory.invoke(level));
            } catch (Throwable throwable) {
                throw new IllegalStateException("Could not create a command-level permission", throwable);
            }
        }
    }

    private static LevelFactory resolveLevelFactory(Class<?> permissionType, ClassLoader loader) {
        MethodHandles.Lookup lookup = MethodHandles.lookup();
        for (Class<?> implementation : permissionType.getDeclaredClasses()) {
            LevelFactory found = tryBindLevelFactory(lookup, implementation);
            if (found != null) return found;
        }
        try {
            Class<?> implementation = Class.forName(permissionType.getName() + "$HasCommandLevel", true, loader);
            LevelFactory found = tryBindLevelFactory(lookup, implementation);
            if (found != null) return found;
        } catch (ClassNotFoundException ignored) { }
        throw new IllegalStateException("Could not create a command-level permission");
    }

    private static LevelFactory tryBindLevelFactory(MethodHandles.Lookup lookup, Class<?> implementation) {
        for (Constructor<?> constructor : implementation.getConstructors()) {
            if (constructor.getParameterCount() != 1 || !constructor.getParameterTypes()[0].isEnum()) continue;
            Class<?> levelType = constructor.getParameterTypes()[0];
            for (Method factory : levelType.getMethods()) {
                if (!Modifier.isStatic(factory.getModifiers()) || factory.getParameterCount() != 1
                        || factory.getParameterTypes()[0] != int.class || factory.getReturnType() != levelType) continue;
                try {
                    return new LevelFactory(lookup.unreflect(factory), lookup.unreflectConstructor(constructor));
                } catch (IllegalAccessException exception) {
                    throw new IllegalStateException("Could not bind command-level permission factory", exception);
                }
            }
        }
        return null;
    }
}
