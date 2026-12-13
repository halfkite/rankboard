package cn.bamgdam.rankboard;

import com.mojang.authlib.GameProfile;
import net.minecraft.SharedConstants;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.world.level.storage.LevelStorageSource;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

/** Exercise the real 1.21.1 Entity command source and capture the join prompt without a socket. */
public final class CommandRegression {
    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var storage = LevelStorageSource.createDefault(Path.of("saves"));
        var fixture = new TestFunction("rankboard", "join", "empty", 20, 0L, true, helper -> helper.succeed());
        try (var world = storage.createAccess("commands");
             var server = GameTestServer.create(Thread.currentThread(), world,
                     ServerPacksSource.createPackRepository(world), List.of(fixture), BlockPos.ZERO)) {
            if (!server.initServer()) throw new AssertionError("GameTestServer failed");
            RankBoardConfig.load(server);
            RankBoardLanguage.load(server);
            var player = new ServerPlayer(server, server.overworld(), new GameProfile(UUID.randomUUID(), "JoinTest"),
                    ClientInformation.createDefault()) {
                String received = "";
                @Override public void sendSystemMessage(Component message) { received += message.getString(); }
                @Override public void sendSystemMessage(Component message, boolean overlay) { received += message.getString(); }
            };
            var join = RankBoardMod.class.getDeclaredMethod("sendJoinExperience", ServerPlayer.class);
            join.setAccessible(true);
            join.invoke(new RankBoardMod(), player);
            if (!player.received.contains(RankBoardLanguage.text(player, "menu.join_compact"))) {
                throw new AssertionError("Missing join prompt: " + player.received);
            }
            System.out.println("JOIN_COMMAND_SOURCE_OK " + player.received);
        } finally {
            Util.shutdownExecutors();
        }
    }
}
