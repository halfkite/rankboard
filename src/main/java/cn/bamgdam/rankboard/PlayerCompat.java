package cn.bamgdam.rankboard;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.World;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.function.Function;

final class PlayerCompat {
    private static final Function<ServerPlayerEntity, World> WORLD_ACCESSOR = resolveWorldAccessor();
    private static final ClassValue<Boolean> FAKE_PLAYER_CLASS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            for (Class<?> current = type; current != null; current = current.getSuperclass()) {
                if (current.getSimpleName().equals("EntityPlayerMPFake")) return Boolean.TRUE;
            }
            return Boolean.FALSE;
        }
    };

    private PlayerCompat() { }

    static MinecraftServer server(ServerPlayerEntity player) {
        return world(player).getServer();
    }

    static World world(ServerPlayerEntity player) {
        return WORLD_ACCESSOR.apply(player);
    }

    static ServerCommandSource source(ServerPlayerEntity player) {
        return PlayerCommandSourceCompat.source(player);
    }

    static boolean isFake(ServerPlayerEntity player) {
        return FAKE_PLAYER_CLASS.get(player.getClass());
    }

    private static Function<ServerPlayerEntity, World> resolveWorldAccessor() {
        for (String name : new String[]{"method_37908", "getWorld"}) {
            try {
                Method method = ServerPlayerEntity.class.getMethod(name);
                if (!Modifier.isStatic(method.getModifiers()) && World.class.isAssignableFrom(method.getReturnType())) {
                    return ServerPlayerEntity::getWorld;
                }
            } catch (NoSuchMethodException ignored) { }
        }
        Method candidate = null;
        for (Method method : ServerPlayerEntity.class.getMethods()) {
            if (Modifier.isStatic(method.getModifiers()) || method.getParameterCount() != 0
                    || !World.class.isAssignableFrom(method.getReturnType())) continue;
            if (method.getName().equals("method_73183") || method.getName().equals("getEntityWorld")) {
                candidate = method;
                break;
            }
            if (candidate == null) candidate = method;
        }
        if (candidate == null) {
            throw new IllegalStateException("No World accessor on " + ServerPlayerEntity.class.getName());
        }
        try {
            MethodHandle handle = MethodHandles.lookup().unreflect(candidate);
            return player -> {
                try {
                    return (World) handle.invoke(player);
                } catch (Throwable throwable) {
                    throw new IllegalStateException("Could not read player's world", throwable);
                }
            };
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException("Could not bind player world accessor", exception);
        }
    }
}
