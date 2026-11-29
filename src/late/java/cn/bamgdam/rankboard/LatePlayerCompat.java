package cn.bamgdam.rankboard;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.World;

final class PlayerCompat {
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
    static MinecraftServer server(ServerPlayerEntity player) { return player.getEntityWorld().getServer(); }
    static World world(ServerPlayerEntity player) { return player.getEntityWorld(); }
    static ServerCommandSource source(ServerPlayerEntity player) {
        return PlayerCommandSourceCompat.source(player);
    }
    static boolean isFake(ServerPlayerEntity player) {
        return FAKE_PLAYER_CLASS.get(player.getClass());
    }
}
