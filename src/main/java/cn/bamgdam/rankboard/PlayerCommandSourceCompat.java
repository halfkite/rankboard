package cn.bamgdam.rankboard;

import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.function.Function;

/** Preserve player permissions and chat output across renamed accessors.
 * Using server.getCommandSource().withEntity(player) retains console privileges. */
final class PlayerCommandSourceCompat {
    private static final Function<ServerPlayerEntity, ServerCommandSource> SOURCE_ACCESSOR = resolveAccessor();

    private PlayerCommandSourceCompat() { }

    static ServerCommandSource source(ServerPlayerEntity player) {
        return SOURCE_ACCESSOR.apply(player);
    }

    private static Function<ServerPlayerEntity, ServerCommandSource> resolveAccessor() {
        for (String name : new String[]{"method_5671", "getCommandSource"}) {
            try {
                Method method = ServerPlayerEntity.class.getMethod(name);
                if (!Modifier.isStatic(method.getModifiers()) && method.getReturnType() == ServerCommandSource.class) {
                    return ServerPlayerEntity::getCommandSource;
                }
            } catch (NoSuchMethodException ignored) { }
        }
        for (Method method : ServerPlayerEntity.class.getMethods()) {
            if (!Modifier.isStatic(method.getModifiers()) && method.getParameterCount() == 0
                    && method.getReturnType() == ServerCommandSource.class) {
                try {
                    MethodHandle handle = MethodHandles.lookup().unreflect(method);
                    return player -> {
                        try {
                            return (ServerCommandSource) handle.invoke(player);
                        } catch (Throwable throwable) {
                            throw new IllegalStateException("Could not read player's command source", throwable);
                        }
                    };
                } catch (IllegalAccessException exception) {
                    throw new IllegalStateException("Could not bind player command source accessor", exception);
                }
            }
        }
        throw new IllegalStateException("No player command source accessor on " + ServerPlayerEntity.class.getName());
    }
}
