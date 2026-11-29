package cn.bamgdam.rankboard;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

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

    static MinecraftServer server(ServerPlayer player) {
        return player.level().getServer();
    }

    static boolean isFake(ServerPlayer player) {
        return FAKE_PLAYER_CLASS.get(player.getClass());
    }
}
