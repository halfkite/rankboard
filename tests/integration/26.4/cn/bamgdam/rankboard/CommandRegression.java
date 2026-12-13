package cn.bamgdam.rankboard;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.CommandNode;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.commands.*;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundCommandsPacket;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.level.storage.LevelStorageSource;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Runs against a fresh, local vanilla GameTest world. No network listener or existing save. */
public final class CommandRegression implements CommandSource {
    private final List<Component> messages = new ArrayList<>();
    private final CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var storage = LevelStorageSource.createDefault(Path.of("saves"));
        try (var world = storage.createAccess("commands");
             var server = GameTestServer.create(Thread.currentThread(), world,
                     ServerPacksSource.createPackRepository(world), Optional.empty(), false, 1)) {
            var init = GameTestServer.class.getDeclaredMethod("initServer");
            init.setAccessible(true);
            check((boolean) init.invoke(server), "GameTestServer failed");
            new CommandRegression().run(server);
            FlightDistanceMathTest.main(args);
            JoinMessageConfigTest.main(args);
            SidebarFlightFormatTest.main(args);
            SidebarUpdateStateTest.main(args);
        } finally {
            net.minecraft.util.Util.shutdownExecutors();
            net.minecraft.util.Util.shutdownTimeSource();
        }
    }

    private void run(GameTestServer server) throws Exception {
        RankBoardConfig.load(server);
        RankBoardLanguage.load(server);
        RankBoardWhitelist.load(server);
        var source = server.createCommandSourceStack().withSource(this);
        var admin = source.withPermission(LevelBasedPermissionSet.OWNER);
        var player = source.withPermission(LevelBasedPermissionSet.ALL);
        long start = System.nanoTime();
        RankBoardCommands.register(dispatcher, new RankBoardMod());
        long registrationMicros = (System.nanoTime() - start) / 1000;
        var parse = ParseBox.fromFullTree(dispatcher);
        var suggestions = SuggestionBox.fromFullTree(dispatcher);
        var root = dispatcher.getRoot().getChild("leaderboard");
        int opNodes = count(root, admin);
        int userNodes = count(root, player);
        check(opNodes <= 250 && userNodes <= 50, "node budget");
        check(!root.getChild("whitelist").canUse(player), "regular user whitelist");
        check(root.getChild("whitelist").canUse(admin), "admin whitelist");
        int combinations = 0;
        for (var period : RankBoardMod.Period.values()) {
            for (var metric : RankBoardMod.Metric.values()) {
                String args = period.command + " " + metric.command;
                for (String prefix : List.of("", "export ", "display show ", "scoreboard show ")) {
                    var result = parse.parse("leaderboard " + prefix + args, ParseContext.of(admin));
                    result.unpack();
                }
                var ctx = dispatcher.parse("leaderboard " + args + " 50", player).getContext().build(args);
                check(CommandArguments.period(ctx) == period && CommandArguments.metric(ctx) == metric, args);
                combinations++;
            }
        }
        check(combinations == 100, "combination count");
        for (String invalid : List.of("daily invalid", "invalid kills", "daily kills 0", "all kills 51",
                "onlinefilter maybe", "whitelist mod add", "displayfilter bogus true")) {
            expectRejected(admin, invalid);
        }
        expectRejected(player, "whitelist setup none");
        expectRejected(player, "display show daily kills Steve");
        for (String yes : List.of("on", "enable", "true")) {
            execute(admin, "onlinefilter " + yes);
            check(LeaderboardState.get(server).isOnlineOnly(), yes);
        }
        for (String no : List.of("off", "disable", "false")) {
            execute(admin, "onlinefilter " + no);
            check(!LeaderboardState.get(server).isOnlineOnly(), no);
        }
        var user = new ServerPlayer(server, server.overworld(), new GameProfile(UUID.randomUUID(), "TestUser"),
                ClientInformation.createDefault());
        var context = new ServerPlayerSuggestionContext(user);
        var buf = new net.minecraft.network.RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess());
        int bytes;
        try {
            ClientboundCommandsPacket.STREAM_CODEC.encode(buf, suggestions.toPacket(user));
            bytes = buf.readableBytes();
            SuggestionBox.fromPacket(ClientboundCommandsPacket.STREAM_CODEC.decode(buf));
        } finally {
            buf.release();
        }
        var state = LeaderboardState.get(server);
        state.setMetricDisplayEnabled(RankBoardMod.Metric.KILLS, false);
        check(suggestions.parse("leaderboard daily ki", context).computeSuggestions().join().isEmpty(), "disabled metric");
        state.setMetricDisplayEnabled(RankBoardMod.Metric.KILLS, true);
        var tab = suggestions.parse("leaderboard daily ki", context).computeSuggestions().join().getList();
        check(tab.size() == 1 && tab.getFirst().getText().equals("kills"), "metric completion " + tab);
        check(tab.getFirst().getTooltip() != null, "missing metric tooltip");
        check(suggestions.parse("leaderboard da", context).computeSuggestions().join().getList()
                .stream().anyMatch(s -> s.getText().equals("daily")), "period completion");
        long tabStart = System.nanoTime();
        for (int i = 0; i < 100; i++) suggestions.parse("leaderboard daily k", context).computeSuggestions().join();
        long tabMicros = (System.nanoTime() - tabStart) / 100_000;
        net.minecraft.server.commands.WhitelistCommand.register(dispatcher);
        execute(admin, "whitelist setup mod");
        contains("/leaderboard whitelist mod add", "名单为空", "/leaderboard whitelist setup");
        execute(admin, "whitelist status");
        contains("模组白名单");
        execute(admin, "whitelist mod add Alex");
        contains("cache reload");
        execute(admin, "modwhitelist list");
        contains("alex");
        execute(admin, "whitelist on");
        contains("须同时");
        execute(admin, "whitelist setup server");
        contains("原版白名单", "/whitelist add", "/whitelist list");
        execute(source.withPermission(LevelBasedPermissionSet.GAMEMASTER), "whitelist help");
        contains("请联系");
        check(messages.stream().noneMatch(m -> m.getString().contains("/whitelist add")), "operator permission");
        java.nio.file.Files.createDirectory(RankBoardConfig.configDirectory(server).resolve("rankboard.properties.tmp"));
        execute(admin, "whitelist setup mod");
        contains("保存白名单设置失败");
        check(state.isWhitelistOnly() && !RankBoardConfig.get().modWhitelistEnabled, "server mode");
        execute(admin, "whitelist setup none");
        contains("无白名单", "/leaderboard whitelist status");
        check(!state.isWhitelistOnly() && !RankBoardConfig.get().modWhitelistEnabled, "none mode");
        execute(admin, "whitelist mod remove Alex");
        check(RankBoardWhitelist.isEmpty(), "legacy list and new commands diverged");
        state.setLanguage(user.getUUID(), "en_us");
        execute(admin.withEntity(user), "whitelist setup mod");
        contains("Mod whitelist", "Add a player");
        execute(admin, "label kills My Kills");
        var renamed = suggestions.parse("leaderboard daily ki", context).computeSuggestions().join().getList();
        check(renamed.getFirst().getTooltip().getString().equals("My Kills"), "custom metric tooltip");
        execute(admin, "label reset all");
        execute(admin, "displayfilter kills disable");
        check(!state.isMetricDisplayEnabled(RankBoardMod.Metric.KILLS), "legacy metric switch");
        execute(admin, "displayfilter kills true");
        check(state.isMetricDisplayEnabled(RankBoardMod.Metric.KILLS), "canonical metric switch");
        Bootstrap.realStdoutPrintln("COMMAND_REGRESSION_OK combinations=" + combinations + " opNodes=" + opNodes
                + " userNodes=" + userNodes + " packetBytes=" + bytes + " registrationUs=" + registrationMicros
                + " averageTabUs=" + tabMicros);
    }

    private static int count(CommandNode<CommandSourceStack> node, CommandSourceStack source) {
        if (!node.canUse(source)) return 0;
        int count = 1;
        for (var child : node.getChildren()) count += count(child, source);
        return count;
    }

    private void execute(CommandSourceStack source, String command) throws CommandSyntaxException {
        messages.clear();
        dispatcher.execute("leaderboard " + command, source);
    }

    private void expectRejected(CommandSourceStack source, String command) throws CommandSyntaxException {
        try {
            execute(source, command);
        } catch (CommandSyntaxException expected) {
            return;
        }
        throw new AssertionError("Unexpectedly accepted " + command);
    }

    private void contains(String... parts) {
        var text = messages.stream().map(Component::getString).toList().toString();
        for (String part : parts) check(text.contains(part), part + " missing from " + text);
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    public void sendSystemMessage(Component message) { messages.add(message); }
    public boolean acceptsSuccess() { return true; }
    public boolean acceptsFailure() { return true; }
    public boolean shouldInformAdmins() { return false; }
}
