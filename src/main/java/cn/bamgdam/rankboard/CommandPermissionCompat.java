package cn.bamgdam.rankboard;

import net.minecraft.server.command.ServerCommandSource;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

final class CommandPermissionCompat {
    private static final Api NEW_API = resolveNewApi();

    private CommandPermissionCompat() { }

    static boolean has(ServerCommandSource source, int level) {
        if (NEW_API == null) return source.hasPermissionLevel(level);
        return NEW_API.has(source, level);
    }

    private static Api resolveNewApi() {
        ClassLoader loader = CommandPermissionCompat.class.getClassLoader();
        try {
            Class<?> permissionClass = Class.forName("net.minecraft.class_12087", true, loader);
            Class<?> levelClass = Class.forName("net.minecraft.class_12094", true, loader);
            Class<?> levelPermissionClass = Class.forName("net.minecraft.class_12087$class_12089", true, loader);
            Class<?> predicateClass = Class.forName("net.minecraft.class_12096", true, loader);

            Method fromLevel = null;
            for (Method candidate : levelClass.getMethods()) {
                if (Modifier.isStatic(candidate.getModifiers()) && candidate.getParameterCount() == 1
                        && candidate.getParameterTypes()[0] == int.class && candidate.getReturnType() == levelClass) {
                    fromLevel = candidate;
                    if (candidate.getName().equals("method_75027") || candidate.getName().equals("fromLevel")) break;
                }
            }
            if (fromLevel == null) throw new NoSuchMethodException("PermissionLevel.fromLevel(int)");

            Constructor<?> constructor = levelPermissionClass.getConstructor(levelClass);
            Object[] levels = new Object[5];
            for (int level = 0; level < levels.length; level++) {
                levels[level] = constructor.newInstance(fromLevel.invoke(null, level));
            }

            Method getPermissions = null;
            for (Method candidate : ServerCommandSource.class.getMethods()) {
                if (candidate.getParameterCount() == 0 && candidate.getReturnType() == predicateClass) {
                    getPermissions = candidate;
                    if (candidate.getName().equals("method_75037") || candidate.getName().equals("getPermissions")) break;
                }
            }
            if (getPermissions == null) throw new NoSuchMethodException("ServerCommandSource.getPermissions()");

            Method hasPermission = null;
            for (Method candidate : predicateClass.getMethods()) {
                if (candidate.getParameterCount() == 1 && candidate.getParameterTypes()[0] == permissionClass
                        && candidate.getReturnType() == boolean.class) {
                    hasPermission = candidate;
                    if (candidate.getName().equals("hasPermission")) break;
                }
            }
            if (hasPermission == null) throw new NoSuchMethodException("PermissionPredicate.hasPermission(permission)");

            MethodHandles.Lookup lookup = MethodHandles.lookup();
            return new Api(
                    lookup.unreflect(getPermissions),
                    lookup.unreflect(hasPermission),
                    lookup.unreflect(fromLevel),
                    lookup.unreflectConstructor(constructor),
                    levels
            );
        } catch (ClassNotFoundException ignored) {
            return null;
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not bind Minecraft command permissions", exception);
        }
    }

    private record Api(MethodHandle getPermissions, MethodHandle hasPermission,
                       MethodHandle fromLevel, MethodHandle permissionCtor, Object[] levels) {
        boolean has(ServerCommandSource source, int level) {
            try {
                Object permission = level >= 0 && level < levels.length
                        ? levels[level]
                        : permissionCtor.invoke(fromLevel.invoke(level));
                Object predicate = getPermissions.invoke(source);
                return (boolean) hasPermission.invoke(predicate, permission);
            } catch (Throwable throwable) {
                throw new IllegalStateException("Could not check Minecraft command permissions", throwable);
            }
        }
    }
}
