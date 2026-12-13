package cn.bamgdam.rankboard;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.LiteralMessage;
//#if FABRIC
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
//#else
//$$ import net.minecraft.server.MinecraftServer;
//$$ import net.neoforged.fml.common.Mod;
//$$ import net.neoforged.neoforge.common.NeoForge;
//$$ import net.neoforged.neoforge.event.RegisterCommandsEvent;
//$$ import net.neoforged.neoforge.event.entity.player.PlayerEvent;
//$$ import net.neoforged.neoforge.event.server.ServerStartedEvent;
//$$ import net.neoforged.neoforge.event.server.ServerStoppingEvent;
//$$ import net.neoforged.neoforge.event.tick.ServerTickEvent;
//#endif
import net.minecraft.world.level.block.Block;
import net.minecraft.core.component.DataComponents;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import net.minecraft.stats.Stats;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.ChatFormatting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.WeekFields;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.net.URI;

//#if FABRIC
public final class RankBoardMod implements ModInitializer {
//#else
//$$ @Mod(RankBoardMod.MOD_ID)
//$$ public final class RankBoardMod {
//#endif
    public static final String MOD_ID = "rankboard";
    static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static final int REFRESH_INTERVAL_TICKS = 600;
    private static final Set<UUID> LOOK_MENU_HELD = new HashSet<>();
    private static final Set<String> REDSTONE_COMPONENTS = Set.of(
            "redstone", "redstone_torch", "repeater", "comparator", "observer", "piston", "sticky_piston",
            "dispenser", "dropper", "hopper", "lever", "tripwire_hook", "target", "daylight_detector",
            "note_block", "redstone_block", "sculk_sensor", "calibrated_sculk_sensor", "lightning_rod",
            "trapped_chest", "powered_rail", "detector_rail", "activator_rail", "rail", "lectern", "jukebox", "bell",
            "redstone_lamp", "tnt", "big_dripleaf", "crafter", "command_block", "chain_command_block",
            "repeating_command_block");
    private static final List<ColorPreset> COLOR_PRESETS = List.of(
            new ColorPreset("black", "黑色", ChatFormatting.BLACK), new ColorPreset("dark_blue", "深蓝色", ChatFormatting.DARK_BLUE),
            new ColorPreset("dark_green", "深绿色", ChatFormatting.DARK_GREEN), new ColorPreset("dark_aqua", "深青色", ChatFormatting.DARK_AQUA),
            new ColorPreset("dark_red", "深红色", ChatFormatting.DARK_RED), new ColorPreset("dark_purple", "深紫色", ChatFormatting.DARK_PURPLE),
            new ColorPreset("gold", "金色", ChatFormatting.GOLD), new ColorPreset("gray", "灰色", ChatFormatting.GRAY),
            new ColorPreset("dark_gray", "深灰色", ChatFormatting.DARK_GRAY), new ColorPreset("blue", "蓝色", ChatFormatting.BLUE),
            new ColorPreset("green", "绿色", ChatFormatting.GREEN), new ColorPreset("aqua", "青色", ChatFormatting.AQUA),
            new ColorPreset("red", "红色", ChatFormatting.RED), new ColorPreset("light_purple", "粉紫色", ChatFormatting.LIGHT_PURPLE),
            new ColorPreset("yellow", "黄色", ChatFormatting.YELLOW), new ColorPreset("white", "白色", ChatFormatting.WHITE));
    private int ticks;

    //#if FABRIC
    @Override
    public void onInitialize() {
        LOGGER.info("RankBoard initialized (Fabric)");
        CommandRegistrationCallback.EVENT.register(this::registerCommands);
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            RuntimeMetricTracker.start(server);
            RankBoardConfig.load(server);
            RankBoardLanguage.load(server);
            RankBoardWhitelist.load(server);
            BoardService.enforceForeignScoreboardPolicy(server);
            StatReader.initialize(server);
            WebDashboard.start(server);
        });
        // QuickBackupMulti can start the restored server from inside SERVER_STOPPED.
        // Clear all server-bound state one phase earlier so the new server cannot
        // reuse stale rbp_/rbo_ objective/session references during its first join.
        ServerLifecycleEvents.SERVER_STOPPING.register(this::cleanupServerState);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.getPlayer();
            // Keep the UUID-keyed statistic cache aligned with the player's current
            // profile name, including a name changed since the last login.
            StatReader.updateName(player.getUUID(), player.getScoreboardName());
            LeaderboardState.get(server).ensurePlayer(player);
            RuntimeMetricTracker.join(server, player);
            AvatarCache.cacheOnJoin(server, player);
            BoardService.restore(player);
            sendJoinExperience(player);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            RuntimeMetricTracker.disconnect(server, handler.getPlayer());
            StatReader.capturePlayer(server, handler.getPlayer());
            LOOK_MENU_HELD.remove(handler.getPlayer().getUUID());
            BoardService.disconnect(handler.getPlayer());
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            RuntimeMetricTracker.tick(server);
            try (var reads = LeaderboardReadScope.open(server)) {
                BoardService.tickCarousel(server);
                BoardService.tickActivity(server);
                handleLookUpSneakMenu(server);
                if (++ticks >= REFRESH_INTERVAL_TICKS) {
                    ticks = 0;
                    LeaderboardState.get(server).rollPeriods(server);
                    BoardService.refreshAll(server);
                    BoardService.enforceForeignScoreboardPolicy(server);
                }
            }
        });
    }
    //#else
    //$$ public RankBoardMod() {
    //$$     LOGGER.info("RankBoard initialized (NeoForge)");
    //$$     NeoForge.EVENT_BUS.addListener(this::registerCommands);
    //$$     NeoForge.EVENT_BUS.addListener(this::onServerStarted);
    //$$     NeoForge.EVENT_BUS.addListener(this::onServerStopping);
    //$$     NeoForge.EVENT_BUS.addListener(this::onPlayerJoin);
    //$$     NeoForge.EVENT_BUS.addListener(this::onPlayerLogout);
    //$$     NeoForge.EVENT_BUS.addListener(this::onServerTick);
    //$$ }
    //$$
    //$$ private void onServerStarted(ServerStartedEvent event) {
    //$$     MinecraftServer server = event.getServer();
    //$$     RuntimeMetricTracker.start(server);
    //$$     RankBoardConfig.load(server);
    //$$     RankBoardLanguage.load(server);
    //$$     RankBoardWhitelist.load(server);
    //$$     BoardService.enforceForeignScoreboardPolicy(server);
    //$$     StatReader.initialize(server);
    //$$     WebDashboard.start(server);
    //$$ }
    //$$
    //$$ private void onServerStopping(ServerStoppingEvent event) {
    //$$     cleanupServerState(event.getServer());
    //$$ }
    //$$
    //$$ private void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) {
    //$$     if (!(event.getEntity() instanceof ServerPlayer player)) return;
    //$$     MinecraftServer server = PlayerCompat.server(player);
    //$$     StatReader.updateName(player.getUUID(), player.getScoreboardName());
    //$$     LeaderboardState.get(server).ensurePlayer(player);
    //$$     RuntimeMetricTracker.join(server, player);
    //$$     AvatarCache.cacheOnJoin(server, player);
    //$$     BoardService.restore(player);
    //$$     sendJoinExperience(player);
    //$$ }
    //$$
    //$$ private void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
    //$$     if (!(event.getEntity() instanceof ServerPlayer player)) return;
    //$$     MinecraftServer server = PlayerCompat.server(player);
    //$$     RuntimeMetricTracker.disconnect(server, player);
    //$$     StatReader.capturePlayer(server, player);
    //$$     LOOK_MENU_HELD.remove(player.getUUID());
    //$$     BoardService.disconnect(player);
    //$$ }
    //$$
    //$$ private void onServerTick(ServerTickEvent.Post event) {
    //$$     MinecraftServer server = event.getServer();
    //$$     RuntimeMetricTracker.tick(server);
    //$$     try (var reads = LeaderboardReadScope.open(server)) {
    //$$         BoardService.tickCarousel(server);
    //$$         BoardService.tickActivity(server);
    //$$         handleLookUpSneakMenu(server);
    //$$         if (++ticks >= REFRESH_INTERVAL_TICKS) {
    //$$             ticks = 0;
    //$$             LeaderboardState.get(server).rollPeriods(server);
    //$$             BoardService.refreshAll(server);
    //$$             BoardService.enforceForeignScoreboardPolicy(server);
    //$$         }
    //$$     }
    //$$ }
    //#endif

    private void cleanupServerState(net.minecraft.server.MinecraftServer server) {
        RuntimeMetricTracker.stop(server);
        PlayerNameColors.clear(server);
        BoardService.clearSessions();
        CacheComparisonService.clear(server);
        WebDashboard.stop();
        StatReader.flushPersistentCache(server);
        StatReader.stopWarmup();
        LeaderboardState.clearCache(server);
        LOOK_MENU_HELD.clear();
    }

    //#if FABRIC
    private void registerCommands(com.mojang.brigadier.CommandDispatcher<CommandSourceStack> dispatcher,
                                  CommandBuildContext registryAccess, Commands.CommandSelection environment) {
    //#else
    //$$ private void registerCommands(RegisterCommandsEvent event) {
    //$$     var dispatcher = event.getDispatcher();
    //$$     CommandBuildContext registryAccess = event.getBuildContext();
    //$$     Commands.CommandSelection environment = event.getCommandSelection();
    //#endif
        RankBoardCommands.register(dispatcher, this);
    }

    int getMetricData(CommandSourceStack source, ServerPlayer player, Metric metric) {
        LeaderboardState state = LeaderboardState.get(source.getServer());
        long value = state.applyCustomMetrics(StatReader.fromPlayer(player, metric)).value(metric);
        source.sendSuccess(() -> Component.literal(localized(source, "data.get", player.getName().getString(),
                localizedMetric(source, metric), String.format(java.util.Locale.ROOT, "%,d", value), format(metric, value)))
                .withStyle(ChatFormatting.AQUA), false);
        return 1;
    }

    int setMetricData(CommandSourceStack source, ServerPlayer player, Metric metric,
                              long input, boolean add) {
        LeaderboardState state = LeaderboardState.get(source.getServer());
        long value = input;
        if (add) {
            long current = state.applyCustomMetrics(StatReader.fromPlayer(player, metric)).value(metric);
            try { value = Math.addExact(current, input); }
            catch (ArithmeticException ignored) { value = Long.MAX_VALUE; }
        }
        state.setMetricOverride(player.getUUID(), metric, value);
        BoardService.refreshAll(source.getServer());
        WebDashboard.invalidateRankings();
        long displayValue = value;
        String feedback = localized(source, add ? "data.add" : "data.set", player.getName().getString(),
                localizedMetric(source, metric), String.format(java.util.Locale.ROOT, "%,d", displayValue),
                format(metric, displayValue), "/leaderboard data reset " + player.getName().getString() + " " + metric.command);
        source.sendSuccess(() -> Component.literal(feedback)
                .withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    int resetMetricData(CommandSourceStack source, ServerPlayer player, Metric metric) {
        boolean removed = LeaderboardState.get(source.getServer()).clearMetricOverride(player.getUUID(), metric);
        BoardService.refreshAll(source.getServer());
        WebDashboard.invalidateRankings();
        String feedback = localized(source, removed ? "data.reset" : "data.reset.none",
                player.getName().getString(), localizedMetric(source, metric));
        source.sendSuccess(() -> Component.literal(feedback)
                .withStyle(removed ? ChatFormatting.GREEN : ChatFormatting.YELLOW), true);
        return 1;
    }

    int resetAllMetricData(CommandSourceStack source, ServerPlayer player) {
        int removed = LeaderboardState.get(source.getServer()).clearMetricOverrides(player.getUUID());
        BoardService.refreshAll(source.getServer());
        WebDashboard.invalidateRankings();
        String feedback = localized(source, "data.reset.all", player.getName().getString(), removed);
        source.sendSuccess(() -> Component.literal(feedback)
                .withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    int menu(CommandSourceStack source) {
        if (RankBoardConfig.get().simpleJoinMessages && source.getEntity() instanceof ServerPlayer player
                && CommandPermissionCompat.has(source, 2)) sendLanguagePrompt(player);
        boolean boardEnabled = false;
        try {
            LeaderboardState.BoardPreference preference = LeaderboardState.get(source.getServer())
                    .boardPreference(source.getEntity() == null ? null : source.getEntity().getUUID());
            boardEnabled = preference != null && preference.enabled();
        } catch (RuntimeException ignored) { }
        Component firstRow = clickable("[" + localized(source, "menu.scores") + "]", ChatFormatting.GOLD, "/leaderboard mine all", localized(source, "menu.tooltip.scores"))
                .copy().append(Component.literal(" "))
                .append(clickable("[" + localized(source, boardEnabled ? "menu.close_board" : "menu.open_board") + "]",
                        boardEnabled ? ChatFormatting.RED : ChatFormatting.GREEN,
                        boardEnabled ? "/leaderboard display off" : "/leaderboard display on",
                        localized(source, boardEnabled ? "menu.tooltip.close_board" : "menu.tooltip.open_board")));
        try {
            boolean enabled = LeaderboardState.get(source.getServer()).isLookMenuEnabled(source.getEntity() == null
                    ? null : source.getEntity().getUUID());
            firstRow = firstRow.copy().append(Component.literal(" ")).append(clickable(
                    "[" + localized(source, enabled ? "menu.close_look" : "menu.open_look") + "]",
                    enabled ? ChatFormatting.RED : ChatFormatting.GREEN,
                    "/leaderboard lookmenu " + !enabled,
                    localized(source, enabled ? "menu.tooltip.close_look" : "menu.tooltip.open_look")));
        } catch (RuntimeException ignored) { }
        Component finalFirstRow = firstRow;
        source.sendSuccess(() -> finalFirstRow, false);

        Component secondRow = Component.empty();
        boolean hasSecondRowButton = false;
        if (RankBoardConfig.get().carouselEnabled) {
            secondRow = secondRow.copy().append(clickable(
                    "[" + localized(source, "menu.carousel") + "]", ChatFormatting.AQUA, "/leaderboard carousel on", localized(source, "menu.tooltip.carousel")));
            hasSecondRowButton = true;
        }
        if (RankBoardConfig.get().websiteButtonEnabled && WebDashboard.isEnabled()) {
            if (hasSecondRowButton) secondRow = secondRow.copy().append(Component.literal(" "));
            secondRow = secondRow.copy().append(websiteButton(source));
            hasSecondRowButton = true;
        }
        if (RankBoardConfig.get().helpVisible(source)) {
            if (hasSecondRowButton) secondRow = secondRow.copy().append(Component.literal(" "));
            secondRow = secondRow.copy().append(clickable(
                    "[" + localized(source, "menu.help") + "]", ChatFormatting.GREEN, "/leaderboard help", localized(source, "menu.tooltip.help")));
            hasSecondRowButton = true;
            secondRow = secondRow.copy().append(Component.literal(" ")).append(clickable(
                    "[" + localized(source, "menu.intro") + "]", ChatFormatting.LIGHT_PURPLE,
                    "/leaderboard intro", localized(source, "menu.tooltip.intro")));
        }
        if (hasSecondRowButton) {
            Component finalSecondRow = secondRow;
            source.sendSuccess(() -> finalSecondRow, false);
        }

        int visible = 0;
        visible += sendMetricMenuRow(source, Metric.PLAY_TIME, Metric.PLACED, Metric.MINED, Metric.DEATHS);
        visible += sendMetricMenuRow(source, Metric.ELYTRA_DISTANCE, Metric.FOOD, Metric.JUMPS, Metric.KILLS);
        visible += sendMetricMenuRow(source, Metric.DAMAGE_TAKEN, Metric.DAMAGE_DEALT, Metric.PVP_KILLS, Metric.BREEDING);
        visible += sendMetricMenuRow(source, Metric.TRADES, Metric.FISHING, Metric.DROPPED, Metric.PICKED_UP);
        visible += sendMetricMenuRow(source, Metric.CRAFTED, Metric.REDSTONE_PLACED, Metric.AFK_TIME);
        visible += sendMetricMenuRow(source, Metric.BEDROCK_BROKEN);
        if (visible == 0) {
            String disabledMessage = localized(source, "menu.all_disabled");
            source.sendSuccess(() -> Component.literal(disabledMessage + "\n").withStyle(ChatFormatting.GRAY), false);
        }
        source.sendSuccess(() -> Component.literal(localized(source, "menu.hint"))
                .withStyle(ChatFormatting.GRAY), false);
        BoardService.sendForeignScoreboardPrompt(source);
        WhitelistGuide.firstSetup(source);
        return 1;
    }

    private int sendMetricMenuRow(CommandSourceStack source, Metric... metrics) {
        Component line = Component.empty();
        int visible = 0;
        for (Metric metric : metrics) {
            if (!LeaderboardState.get(source.getServer()).isMetricDisplayEnabled(metric)) continue;
            String label = localizedMetric(source, metric);
            Component button = clickable("[" + label + "]", metric,
                    "/leaderboard display show all " + metric.command,
                    localized(source, "menu.tooltip.metric").replace("{0}", label));
            if (visible > 0) line = line.copy().append(Component.literal(" "));
            line = line.copy().append(button);
            visible++;
        }
        if (visible > 0) {
            Component finalLine = line;
            source.sendSuccess(() -> finalLine, false);
        }
        return visible;
    }

    int metricIntroduction(CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal("=== " + localized(source, "menu.intro") + " ===")
                .withStyle(ChatFormatting.GOLD), false);
        for (Metric metric : Metric.values()) {
            if (!LeaderboardState.get(source.getServer()).isMetricDisplayEnabled(metric)) continue;
            String label = localizedMetric(source, metric);
            String description = localized(source, "metric.description." + metric.command);
            Component line = clickable("[" + label + "]", metric, "/leaderboard display show all " + metric.command,
                    localized(source, "menu.tooltip.metric").replace("{0}", label))
                    .copy().append(Component.literal(" " + description).withStyle(ChatFormatting.GRAY));
            source.sendSuccess(() -> line, false);
        }
        return 1;
    }

    int showMyScores(CommandSourceStack source, int days, String label) {
        try {
            ServerPlayer player = source.getPlayerOrException();
            Period selectedPeriod = days < 0 ? Period.ALL
                    : (days <= 1 ? Period.DAILY : (days <= 7 ? Period.WEEKLY : Period.MONTHLY));
            BoardService.enableOverview(source, selectedPeriod);
            LeaderboardState state = LeaderboardState.get(source.getServer());
            String periodText = localizedPeriod(player, selectedPeriod);
            source.sendSuccess(() -> Component.literal("=== " + localized(source, "menu.scores") + " · " + periodText + " ===").withStyle(ChatFormatting.GOLD), false);
            LocalDate today = LocalDate.now();
            for (Metric metric : Metric.values()) {
                if (!state.isMetricDisplayEnabled(metric)) continue;
                long value;
                if (days < 0) value = metric.read(player);
                else value = state.range(source.getServer(), today.minusDays(days - 1L), today, metric)
                        .values().getOrDefault(player.getUUID(), 0L);
                long score = value;
                source.sendSuccess(() -> RankBoardColors.text(localizedMetric(source, metric) + "  ", metric)
                        .append(Component.literal(format(metric, score)).withStyle(ChatFormatting.AQUA)), false);
            }
            Component periods = clickable("[" + localized(source, "period.all") + "]", ChatFormatting.GOLD, "/leaderboard mine all", "查看累计分数")
                    .copy().append(Component.literal(" "))
                    .append(clickable("[" + localized(source, "period.day") + "]", ChatFormatting.YELLOW, "/leaderboard mine day", "查看最近一日分数"))
                    .append(Component.literal(" "))
                    .append(clickable("[" + localized(source, "period.week") + "]", ChatFormatting.AQUA, "/leaderboard mine week", "查看最近一周分数"))
                    .append(Component.literal(" "))
                    .append(clickable("[" + localized(source, "period.month") + "]", ChatFormatting.LIGHT_PURPLE, "/leaderboard mine month", "查看最近一月分数"));
            source.sendSuccess(() -> periods, false);
            return 1;
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException exception) {
            source.sendFailure(Component.literal("该命令只能由玩家执行。"));
            return 0;
        } catch (RuntimeException exception) {
            source.sendFailure(Component.literal("个人分数读取失败：" + exception.getMessage()));
            return 0;
        }
    }

    int listConfig(CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal("=== RankBoard 配置 ===").withStyle(ChatFormatting.GOLD), false);
        for (String key : RankBoardConfig.optionKeys()) {
            String value = RankBoardConfig.value(key);
            source.sendSuccess(() -> Component.literal(key + " = " + (value.isEmpty() ? "(空/自动)" : value))
                    .withStyle(RankBoardConfig.isWebOption(key) ? ChatFormatting.AQUA : ChatFormatting.GRAY), false);
        }
        source.sendSuccess(() -> Component.literal("使用 /leaderboard config get <配置项> 查看说明；"
                + "使用 /leaderboard config set <配置项> <值> 修改。")
                .withStyle(ChatFormatting.DARK_GRAY), false);
        return RankBoardConfig.optionKeys().size();
    }

    int getConfig(CommandSourceStack source, String key) {
        if (!RankBoardConfig.isKnownOption(key)) {
            source.sendFailure(Component.literal("未知配置项：" + key));
            return 0;
        }
        String value = RankBoardConfig.value(key);
        source.sendSuccess(() -> Component.literal(key + " = " + (value.isEmpty() ? "(空/自动)" : value))
                .withStyle(ChatFormatting.GOLD), false);
        source.sendSuccess(() -> Component.literal(RankBoardConfig.description(key)).withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    int setCarouselColor(CommandSourceStack source, boolean followMetric) {
        try {
            String value = RankBoardConfig.set(source.getServer(), "carousel-color-follow-metric",
                    Boolean.toString(followMetric));
            source.sendSuccess(() -> Component.literal("已设置轮播标题颜色："
                    + (followMetric ? "跟随当前榜单颜色" : "固定青色")
                    + " (carousel-color-follow-metric=" + value + ")").withStyle(ChatFormatting.GREEN), true);
            return 1;
        } catch (java.io.IOException | IllegalArgumentException exception) {
            source.sendFailure(Component.literal("轮播颜色设置失败：" + exception.getMessage()));
            return 0;
        }
    }

    int setCarouselColorStatus(CommandSourceStack source) {
        boolean followMetric = RankBoardConfig.get().carouselColorFollowMetric;
        source.sendSuccess(() -> Component.literal("轮播标题颜色："
                + (followMetric ? "跟随当前榜单颜色" : "固定青色")
                + " (carousel-color-follow-metric=" + followMetric + ")").withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    int setWebThemeMode(CommandSourceStack source, boolean followIcon) {
        try {
            RankBoardConfig.set(source.getServer(), "web-theme-follow-icon", Boolean.toString(followIcon));
            if (!followIcon) RankBoardConfig.set(source.getServer(), "web-theme-base", "auto");
            boolean running = WebDashboard.restart(source.getServer());
            source.sendSuccess(() -> Component.literal("网页主题已切换为："
                    + (followIcon ? "读取服务器图标颜色" : "默认蓝色系")).withStyle(ChatFormatting.GREEN), true);
            if (!running) source.sendFailure(Component.literal("配置已保存，但网页服务重启失败。"));
            return running ? 1 : 0;
        } catch (IllegalArgumentException | java.io.IOException exception) {
            source.sendFailure(Component.literal("网页主题设置失败：" + exception.getMessage()));
            return 0;
        }
    }

    int setWebThemeRgb(CommandSourceStack source, String color) {
        try {
            String normalized = RankBoardConfig.set(source.getServer(), "web-theme-base", color);
            RankBoardConfig.set(source.getServer(), "web-theme-follow-icon", "false");
            boolean running = WebDashboard.restart(source.getServer());
            source.sendSuccess(() -> Component.literal("网页主题已切换为 RGB 色系：" + normalized)
                    .withStyle(ChatFormatting.GREEN), true);
            if (!running) source.sendFailure(Component.literal("配置已保存，但网页服务重启失败。"));
            return running ? 1 : 0;
        } catch (IllegalArgumentException | java.io.IOException exception) {
            source.sendFailure(Component.literal("RGB 颜色无效，请使用 #RRGGBB：" + exception.getMessage()));
            return 0;
        }
    }

    int webThemeModeStatus(CommandSourceStack source) {
        boolean followIcon = Boolean.parseBoolean(RankBoardConfig.value("web-theme-follow-icon"));
        String base = RankBoardConfig.value("web-theme-base");
        String mode = followIcon ? "读取服务器图标颜色" : (base.equalsIgnoreCase("auto") ? "默认蓝色系" : "RGB 色系 " + base);
        source.sendSuccess(() -> Component.literal("网页主题：" + mode
                + " (web-theme-follow-icon=" + followIcon + ")").withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    int modifyWebSwitchPeer(CommandSourceStack source, boolean add, String address) {
        java.util.LinkedHashSet<String> peers = new java.util.LinkedHashSet<>();
        String configured = RankBoardConfig.value("web-switcher-peers");
        if (!configured.isBlank()) {
            for (String peer : configured.split(",")) if (!peer.isBlank()) peers.add(peer.strip());
        }
        boolean changed = add ? peers.add(address.strip()) : peers.remove(address.strip());
        if (!changed) {
            source.sendSuccess(() -> Component.literal(add ? "该网页地址已经存在。" : "未找到该网页地址。"), false);
            return 0;
        }
        return setConfig(source, "web-switcher-peers", String.join(",", peers));
    }

    int webSwitchList(CommandSourceStack source) {
        String configured = RankBoardConfig.value("web-switcher-peers");
        source.sendSuccess(() -> Component.literal(configured.isBlank()
                ? "未配置其他 RankBoard 网页。"
                : "其他 RankBoard 网页：" + configured).withStyle(ChatFormatting.GRAY), false);
        return configured.isBlank() ? 0 : configured.split(",").length;
    }

    int webSwitchStatus(CommandSourceStack source) {
        String name = RankBoardConfig.value("web-switcher-name");
        String weight = RankBoardConfig.value("web-switcher-weight");
        String peers = RankBoardConfig.value("web-switcher-peers");
        source.sendSuccess(() -> Component.literal("网页切换：名称=" + name + "，权重=" + weight
                + "，其他网页=" + (peers.isBlank() ? "无" : peers)).withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    int setConfig(CommandSourceStack source, String key, String value) {
        if (!RankBoardConfig.isKnownOption(key)) {
            source.sendFailure(Component.literal("未知配置项：" + key));
            return 0;
        }
        try {
            boolean webOption = RankBoardConfig.isWebOption(key);
            String normalized = RankBoardConfig.set(source.getServer(), key, value);
            if (key.equals("mod-whitelist-enabled")) {
                LeaderboardState.get(source.getServer()).setWhitelistModeConfigured();
                BoardService.refreshAll(source.getServer());
                WebDashboard.invalidateRankings();
            }
            if (key.equals("scoreboard-name-color-enabled") || key.equals("player-name-color-render-mode")
                    || key.startsWith("metric-color-")) refreshColors(source.getServer());
            if (key.equals("bedrock-break-leaderboard-enabled")) {
                BoardService.refreshAll(source.getServer());
                WebDashboard.invalidateRankings();
            }
            if (key.equals("scoreboard-recipient-filter")) BoardService.refreshAll(source.getServer());
            if (key.startsWith("metric-label-")) refreshMetricLabels(source.getServer());
            boolean webRunning = !webOption || WebDashboard.restart(source.getServer());
            source.sendSuccess(() -> Component.literal("已保存配置：" + key + " = "
                    + (normalized.isEmpty() ? "(空/自动)" : normalized)).withStyle(ChatFormatting.GREEN), true);
            if (!webRunning) {
                source.sendFailure(Component.literal("配置已保存，但网页服务重启失败；请检查服务器日志和监听地址。"));
            }
            return webRunning ? 1 : 0;
        } catch (IllegalArgumentException exception) {
            source.sendFailure(Component.literal("配置值无效：" + exception.getMessage()));
        } catch (java.io.IOException exception) {
            source.sendFailure(Component.literal("配置保存失败：" + exception.getMessage()));
            LOGGER.error("Could not save RankBoard config {}", key, exception);
        }
        return 0;
    }

    int reloadConfig(CommandSourceStack source) {
        RankBoardConfig.load(source.getServer());
        RankBoardLanguage.load(source.getServer());
        refreshColors(source.getServer());
        BoardService.refreshAll(source.getServer());
        boolean webRunning = WebDashboard.restart(source.getServer());
        if (!webRunning) {
            source.sendFailure(Component.literal("配置已重载，但网页服务启动失败；请检查服务器日志和网页配置。"));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("RankBoard 主配置与网页配置已重载；历史统计未重新扫描。")
                .withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    int clearRateLimits(CommandSourceStack source) {
        int cleared = WebDashboard.clearRateLimits();
        source.sendSuccess(() -> Component.literal("已清除 " + cleared + " 个网页限流与 API 累计冷却记录。")
                .withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    int setLanguage(CommandSourceStack source, String language) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("此设置仅限玩家使用 / This setting is for players only."));
            return 0;
        }
        if (!RankBoardLanguage.exists(language)) {
            source.sendFailure(Component.literal("未知语言包 / Unknown language pack: " + language));
            return 0;
        }
        LeaderboardState.get(source.getServer()).setLanguage(player.getUUID(), language);
        source.sendSuccess(() -> Component.literal(RankBoardLanguage.text(player, "language.selected",
                RankBoardLanguage.text(player, "language.name"))), false);
        if (CommandPermissionCompat.has(source, 2)) {
            player.sendSystemMessage(languageDefaultPrompt(player, language), false);
        }
        return 1;
    }

    int setDefaultLanguage(CommandSourceStack source, String language) {
        if (!RankBoardLanguage.exists(language)) {
            source.sendFailure(Component.literal("未知语言包 / Unknown language pack: " + language));
            return 0;
        }
        try {
            String normalized = RankBoardConfig.set(source.getServer(), "default-language", language);
            int players = LeaderboardState.get(source.getServer()).setLanguageForAll(source.getServer(), normalized);
            BoardService.refreshAll(source.getServer());
            source.sendSuccess(() -> Component.literal("全服默认聊天语言已设置为 " + normalized
                    + "，已更新 " + players + " 位玩家 / Server-wide default chat language set to "
                    + normalized + " for " + players + " players.").withStyle(ChatFormatting.GREEN), true);
            return 1;
        } catch (IllegalArgumentException | java.io.IOException exception) {
            source.sendFailure(Component.literal("全服默认语言设置失败 / Failed to set server default language: "
                    + exception.getMessage()));
            return 0;
        }
    }

    private static Component languageDefaultPrompt(ServerPlayer player, String language) {
        String label = language.equalsIgnoreCase("en_us") ? "English"
                : language.equalsIgnoreCase("zh_cn") ? "中文" : language;
        return Component.literal(RankBoardLanguage.text(player, "language.default_prompt", label)).withStyle(ChatFormatting.GRAY)
                .copy().append(Component.literal(" "))
                .append(clickable("[" + RankBoardLanguage.text(player, "language.default_button") + "]",
                        ChatFormatting.GREEN, "/leaderboard language default " + language,
                        RankBoardLanguage.text(player, "language.default_tooltip")));
    }

    int languageStatus(CommandSourceStack source) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("此设置仅限玩家使用 / This setting is for players only."));
            return 0;
        }
        LeaderboardState state = LeaderboardState.get(source.getServer());
        String selected = state.needsLanguageChoice(player.getUUID()) ? "未选择 / Not selected" : state.language(player.getUUID());
        source.sendSuccess(() -> Component.literal("聊天提示语言 / Chat prompt language: " + selected)
                .withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    private void sendLanguagePrompt(ServerPlayer player) {
        if (LeaderboardState.get(PlayerCompat.server(player)).needsLanguageChoice(player.getUUID())) {
            player.sendSystemMessage(languageButtons("请选择语言 / Select language: "), false);
        }
    }

    static Component languageButtons(String heading) {
        return Component.literal(heading).withStyle(ChatFormatting.GRAY)
                .copy().append(clickable("[中文]", ChatFormatting.GOLD,
                        "/leaderboard language zh_cn", "使用中文聊天提示 / Use Chinese chat prompts"))
                .append(Component.literal(" "))
                .append(clickable("[English]", ChatFormatting.AQUA,
                        "/leaderboard language en_us", "Use English chat prompts / 使用英文聊天提示"));
    }

    private void sendJoinExperience(ServerPlayer player) {
        if (PlayerCompat.isFake(player)) return;
        RankBoardConfig config = RankBoardConfig.get();
        CommandSourceStack source = player.createCommandSourceStack();
        if (config.simpleJoinMessages) {
            if (config.joinMenuEnabled && LeaderboardState.get(PlayerCompat.server(player)).isJoinMenuEnabled(player.getUUID())) {
                source.sendSuccess(() -> clickable("[" + localized(source, "menu.join_compact") + "]",
                        ChatFormatting.GOLD, "/leaderboard", localized(source, "menu.tooltip.expand_details")), false);
            }
            return;
        }
        boolean op = CommandPermissionCompat.has(source, 2);
        if (op) sendLanguagePrompt(player);
        if (config.welcomeEnabled) {
            player.sendSystemMessage(Component.literal(RankBoardLanguage.text(player, "welcome",
                    config.displayName(PlayerCompat.server(player)))).withStyle(ChatFormatting.GRAY)
                    , false);
        }
        if (config.joinWebHintEnabled && WebDashboard.isEnabled()) {
            player.sendSystemMessage(Component.literal(RankBoardLanguage.text(player, "web_hint",
                    config.webAddress(PlayerCompat.server(player))))
                    .withStyle(ChatFormatting.AQUA), false);
        }
        if (op
                && Boolean.parseBoolean(RankBoardConfig.value("web-switcher-op-hint-enabled"))
                && RankBoardConfig.value("web-switcher-name").equalsIgnoreCase("auto")
                && WebDashboard.hasSwitcherPeers()) {
            Component switcherHint = Component.literal(RankBoardLanguage.text(player, "web_switcher.op_hint",
                            WebDashboard.switcherDisplayName())).withStyle(ChatFormatting.GRAY)
                    .copy().append(Component.literal(" "))
                    .append(Component.literal("[" + RankBoardLanguage.text(player, "web_switcher.set_name") + "]")
                            .setStyle(TextCompat.suggest(Style.EMPTY.withColor(ChatFormatting.AQUA),
                                    "/leaderboard webswitch name ",
                                    Component.literal("/leaderboard webswitch name <名称>"))));
            player.sendSystemMessage(switcherHint, false);
        }
        if (config.joinMenuEnabled
                && LeaderboardState.get(PlayerCompat.server(player)).isJoinMenuEnabled(player.getUUID())) {
            if (op) {
                menu(source);
            } else {
                source.sendSuccess(() -> clickable("[" + localized(source, "menu.expand_details") + "]",
                        ChatFormatting.GOLD, "/leaderboard", localized(source, "menu.tooltip.expand_details")), false);
            }
        }
    }

    private void handleLookUpSneakMenu(net.minecraft.server.MinecraftServer server) {
        if (!RankBoardConfig.get().lookUpSneakMenuEnabled) return;
        LeaderboardState state = null;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            boolean active = player.isShiftKeyDown() && player.getXRot() <= -60.0F;
            if (!active) {
                if (!LOOK_MENU_HELD.isEmpty()) LOOK_MENU_HELD.remove(player.getUUID());
                continue;
            }
            if (PlayerCompat.isFake(player)) continue;
            if (state == null) state = LeaderboardState.get(server);
            if (!state.isLookMenuEnabled(player.getUUID())) {
                LOOK_MENU_HELD.remove(player.getUUID());
                continue;
            }
            if (LOOK_MENU_HELD.add(player.getUUID())) menu(player.createCommandSourceStack());
        }
    }

    static Component clickable(String label, ChatFormatting color, String command, String hover) {
        return Component.literal(label).setStyle(TextCompat.interactive(Style.EMPTY.withColor(color), command, Component.literal(hover)));
    }

    static String localized(CommandSourceStack source, String key, Object... arguments) {
        return source.getEntity() instanceof ServerPlayer player
                ? RankBoardLanguage.text(player, key, arguments)
                : RankBoardLanguage.defaultText(key, arguments);
    }

    static String localizedMetric(CommandSourceStack source, Metric metric) {
        String configured = metric.label();
        String defaultLabel = RankBoardConfig.defaultValue("metric-label-" + metric.command);
        return configured.equals(defaultLabel) ? localized(source, "metric." + metric.command) : configured;
    }

    /** Resolves a metric label for a player's selected language while preserving custom labels. */
    static String localizedMetric(ServerPlayer player, Metric metric) {
        String configured = metric.label();
        String defaultLabel = RankBoardConfig.defaultValue("metric-label-" + metric.command);
        if (!configured.equals(defaultLabel)) return configured;
        return RankBoardLanguage.text(player, "metric." + metric.command);
    }

    /** Resolves a period label for a player's selected language. */
    static String localizedPeriod(ServerPlayer player, Period period) {
        String key = switch (period) {
            case DAILY -> "period.day";
            case WEEKLY -> "period.week";
            case MONTHLY -> "period.month";
            case YEARLY -> "period.year";
            case ALL -> "period.all";
        };
        return RankBoardLanguage.text(player, key);
    }

    static String localizedPeriod(CommandSourceStack source, Period period) {
        String key = switch (period) {
            case DAILY -> "period.day";
            case WEEKLY -> "period.week";
            case MONTHLY -> "period.month";
            case YEARLY -> "period.year";
            case ALL -> "period.all";
        };
        return localized(source, key);
    }

    private static Component clickable(String label, Metric metric, String command, String hover) {
        return Component.literal(label).setStyle(TextCompat.interactive(
                Style.EMPTY.withColor(RankBoardColors.renderedRgb(metric)), command, Component.literal(hover)));
    }

    static Component websiteButton(CommandSourceStack source) {
        String address = RankBoardConfig.get().webAddress(source.getServer());
        if (!address.startsWith("http://") && !address.startsWith("https://")) address = "http://" + address;
        try {
            URI uri = URI.create(address);
            if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null) throw new IllegalArgumentException();
            return Component.literal("[" + localized(source, "menu.website") + "]").setStyle(TextCompat.openUrl(
                    Style.EMPTY.withColor(ChatFormatting.AQUA), address, Component.literal("打开 RankBoard 网页排行榜")));
        } catch (RuntimeException exception) {
            return Component.literal("[网站地址无效]").withStyle(ChatFormatting.DARK_GRAY);
        }
    }

    int setLookMenu(CommandSourceStack source, boolean enabled) {
        try {
            ServerPlayer player = source.getPlayerOrException();
            LeaderboardState.get(source.getServer()).setLookMenuEnabled(player.getUUID(), enabled);
            LOOK_MENU_HELD.remove(player.getUUID());
            source.sendSuccess(() -> Component.literal(enabled
                    ? "已开启自己的抬头+蹲起菜单。"
                    : "已关闭自己的抬头+蹲起菜单；可输入 /leaderboard lookmenu true 重新开启。"), false);
            return 1;
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException exception) {
            source.sendFailure(Component.literal("该命令只能由玩家执行。"));
            return 0;
        }
    }

    int lookMenuStatus(CommandSourceStack source) {
        try {
            boolean personal = LeaderboardState.get(source.getServer())
                    .isLookMenuEnabled(source.getPlayerOrException().getUUID());
            boolean global = RankBoardConfig.get().lookUpSneakMenuEnabled;
            source.sendSuccess(() -> Component.literal("自己的抬头+蹲起菜单："
                    + (personal ? "已开启" : "已关闭") + "；全服功能：" + (global ? "已开启" : "已关闭")), false);
            return personal && global ? 1 : 0;
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException exception) {
            source.sendFailure(Component.literal("该命令只能由玩家执行。"));
            return 0;
        }
    }

    int setJoinMenu(CommandSourceStack source, boolean enabled) {
        try {
            ServerPlayer player = source.getPlayerOrException();
            LeaderboardState.get(source.getServer()).setJoinMenuEnabled(player.getUUID(), enabled);
            source.sendSuccess(() -> Component.literal(enabled
                    ? "已开启自己的进服排行榜菜单。"
                    : "已关闭自己的进服排行榜菜单；仍可输入 /leaderboard 手动打开。"), false);
            return 1;
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException exception) {
            source.sendFailure(Component.literal("该命令只能由玩家执行。"));
            return 0;
        }
    }

    int joinMenuStatus(CommandSourceStack source) {
        try {
            boolean personal = LeaderboardState.get(source.getServer())
                    .isJoinMenuEnabled(source.getPlayerOrException().getUUID());
            boolean global = RankBoardConfig.get().joinMenuEnabled;
            source.sendSuccess(() -> Component.literal("自己的进服排行榜菜单："
                    + (personal ? "已开启" : "已关闭") + "；全服功能：" + (global ? "已开启" : "已关闭")), false);
            return personal && global ? 1 : 0;
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException exception) {
            source.sendFailure(Component.literal("该命令只能由玩家执行。"));
            return 0;
        }
    }

    int setGlobalLookMenu(CommandSourceStack source, boolean enabled) {
        try {
            RankBoardConfig.set(source.getServer(), "look-up-sneak-menu-enabled", Boolean.toString(enabled));
            LOOK_MENU_HELD.clear();
            source.sendSuccess(() -> Component.literal(enabled
                    ? "已开启全服抬头+蹲起菜单；玩家个人关闭状态保持不变。"
                    : "已关闭全服所有玩家的抬头+蹲起菜单。"), true);
            return 1;
        } catch (java.io.IOException exception) {
            source.sendFailure(Component.literal("全服抬头蹲起菜单设置保存失败：" + exception.getMessage()));
            return 0;
        }
    }

    int globalLookMenuStatus(CommandSourceStack source) {
        boolean enabled = RankBoardConfig.get().lookUpSneakMenuEnabled;
        source.sendSuccess(() -> Component.literal("全服抬头+蹲起菜单：" + (enabled ? "已开启" : "已关闭")), false);
        return enabled ? 1 : 0;
    }

    int setNameColor(CommandSourceStack source, String mode) {
        try {
            String normalized = RankBoardConfig.set(source.getServer(), "scoreboard-name-color-enabled", mode);
            BoardService.refreshAll(source.getServer());
            PlayerNameColors.refreshAll(source.getServer());
            source.sendSuccess(() -> Component.literal("全服玩家名字颜色模式：" + normalized), true);
            return 1;
        } catch (IllegalArgumentException | java.io.IOException exception) {
            source.sendFailure(Component.literal("名字颜色模式保存失败：" + exception.getMessage()));
            return 0;
        }
    }

    int nameColorStatus(CommandSourceStack source) {
        String mode = RankBoardConfig.get().nameColorMode.serialized;
        String render = RankBoardConfig.get().nameColorRenderMode.serialized;
        source.sendSuccess(() -> Component.literal("全服玩家名字颜色模式：" + mode + "；渲染：" + render), false);
        return RankBoardConfig.get().nameColorMode == RankBoardConfig.NameColorMode.DISABLED ? 0 : 1;
    }

    int showMetricLabel(CommandSourceStack source, Metric metric) {
        source.sendSuccess(() -> Component.literal(metric.command + " = " + metric.label()), false);
        return 1;
    }

    int setMetricLabel(CommandSourceStack source, Metric metric, String value) {
        return saveMetricLabel(source, metric, value, "已设置");
    }

    int resetMetricLabel(CommandSourceStack source, Metric metric) {
        String key = "metric-label-" + metric.command;
        return saveMetricLabel(source, metric, RankBoardConfig.defaultValue(key), "已恢复默认");
    }

    int resetAllMetricLabels(CommandSourceStack source) {
        try {
            for (Metric metric : Metric.values()) {
                String key = "metric-label-" + metric.command;
                RankBoardConfig.set(source.getServer(), key, RankBoardConfig.defaultValue(key));
            }
            refreshMetricLabels(source.getServer());
            source.sendSuccess(() -> Component.literal("已恢复全部榜单默认名称。"), true);
            return Metric.values().length;
        } catch (java.io.IOException exception) {
            source.sendFailure(Component.literal("榜单名称保存失败：" + exception.getMessage()));
            return 0;
        }
    }

    int listMetricLabels(CommandSourceStack source) {
        for (Metric metric : Metric.values()) {
            source.sendSuccess(() -> Component.literal(metric.command + " = " + metric.label()), false);
        }
        return Metric.values().length;
    }

    private int saveMetricLabel(CommandSourceStack source, Metric metric, String value, String action) {
        try {
            String normalized = RankBoardConfig.set(source.getServer(), "metric-label-" + metric.command, value);
            refreshMetricLabels(source.getServer());
            source.sendSuccess(() -> Component.literal(action + " " + metric.command + "：" + normalized), true);
            return 1;
        } catch (IllegalArgumentException | java.io.IOException exception) {
            source.sendFailure(Component.literal("榜单名称保存失败：" + exception.getMessage()));
            return 0;
        }
    }

    private static void refreshMetricLabels(net.minecraft.server.MinecraftServer server) {
        BoardService.refreshAll(server);
        WebDashboard.invalidateRankings();
    }

    int setMetricColor(CommandSourceStack source, Metric metric, String value) {
        return saveMetricColor(source, metric, presetHex(value), "已设置");
    }

    int showColorPresets(CommandSourceStack source, Metric metric) {
        String current = RankBoardConfig.value("metric-color-" + metric.command);
        source.sendSuccess(() -> Component.literal(metric.label() + "当前颜色：")
                .append(RankBoardColors.text(current, metric))
                .append(Component.literal("；点击选择预设色：").withStyle(ChatFormatting.GRAY)), false);
        for (int row = 0; row < 4; row++) {
            Component line = Component.empty();
            for (int column = 0; column < 4; column++) {
                ColorPreset preset = COLOR_PRESETS.get(row * 4 + column);
                if (column > 0) line = line.copy().append(Component.literal(" "));
                line = line.copy().append(clickable("[" + preset.key + " " + preset.label + "]", preset.formatting,
                        "/leaderboard color " + metric.command + " " + preset.key,
                        "点击设置 " + metric.label() + " 为 " + preset.key + " / " + preset.label));
            }
            Component completed = line;
            source.sendSuccess(() -> completed, false);
        }
        return COLOR_PRESETS.size();
    }

    static java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions>
    suggestColorPresets(com.mojang.brigadier.suggestion.SuggestionsBuilder builder) {
        String remaining = builder.getRemainingLowerCase();
        for (ColorPreset preset : COLOR_PRESETS) {
            if (preset.key.startsWith(remaining)) {
                builder.suggest(preset.key, new LiteralMessage(preset.label));
            }
        }
        return builder.buildFuture();
    }

    private static String presetHex(String value) {
        for (ColorPreset preset : COLOR_PRESETS) {
            if (preset.key.equalsIgnoreCase(value)) return preset.hex();
        }
        return value;
    }

    int resetMetricColor(CommandSourceStack source, Metric metric) {
        String key = "metric-color-" + metric.command;
        return saveMetricColor(source, metric, RankBoardConfig.defaultValue(key), "已恢复默认");
    }

    int resetAllMetricColors(CommandSourceStack source) {
        try {
            for (Metric metric : Metric.values()) {
                String key = "metric-color-" + metric.command;
                RankBoardConfig.set(source.getServer(), key, RankBoardConfig.defaultValue(key));
            }
            refreshColors(source.getServer());
            source.sendSuccess(() -> Component.literal("已恢复全部榜单默认颜色。"), true);
            return Metric.values().length;
        } catch (java.io.IOException exception) {
            source.sendFailure(Component.literal("颜色配置保存失败：" + exception.getMessage()));
            return 0;
        }
    }

    int listMetricColors(CommandSourceStack source) {
        for (Metric metric : Metric.values()) {
            String value = RankBoardConfig.value("metric-color-" + metric.command);
            Component entry = clickable("[" + metric.label() + " / " + metric.command + "] " + value,
                    metric, "/leaderboard color " + metric.command,
                    "点击打开 " + metric.label() + " 的原版 16 色预选");
            source.sendSuccess(() -> entry, false);
        }
        return Metric.values().length;
    }

    private int saveMetricColor(CommandSourceStack source, Metric metric, String value, String action) {
        String key = "metric-color-" + metric.command;
        try {
            String normalized = RankBoardConfig.set(source.getServer(), key, value);
            refreshColors(source.getServer());
            source.sendSuccess(() -> RankBoardColors.text(action + " " + metric.label() + "：" + normalized, metric), true);
            return 1;
        } catch (IllegalArgumentException | java.io.IOException exception) {
            source.sendFailure(Component.literal("颜色配置保存失败：" + exception.getMessage()));
            return 0;
        }
    }

    private static void refreshColors(net.minecraft.server.MinecraftServer server) {
        BoardService.refreshAll(server);
        PlayerNameColors.refreshAll(server);
    }

    int setMetricDisplay(CommandSourceStack source, Metric metric, boolean enabled) {
        LeaderboardState.get(source.getServer()).setMetricDisplayEnabled(metric, enabled);
        BoardService.refreshAll(source.getServer());
        WebDashboard.invalidateRankings();
        source.sendSuccess(() -> Component.literal(enabled ? metric.label() + " 已恢复显示。" : metric.label() + " 已禁止显示。"), true);
        return 1;
    }

    /** Displays enabled metrics first and disabled metrics second, with one-click +/- toggles. */
    int metricToggleMenu(CommandSourceStack source) {
        LeaderboardState state = LeaderboardState.get(source.getServer());
        source.sendSuccess(() -> Component.literal("=== " + localized(source, "metric.toggle.heading") + " ===")
                .withStyle(ChatFormatting.GOLD), false);
        sendMetricToggleSection(source, state, true);
        sendMetricToggleSection(source, state, false);
        return Metric.values().length;
    }

    private void sendMetricToggleSection(CommandSourceStack source, LeaderboardState state, boolean enabled) {
        List<Metric> metrics = java.util.Arrays.stream(Metric.values())
                .filter(metric -> state.isMetricDisplayEnabled(metric) == enabled)
                .toList();
        if (metrics.isEmpty()) return;
        String heading = localized(source, enabled ? "metric.toggle.enabled_heading" : "metric.toggle.disabled_heading");
        source.sendSuccess(() -> Component.literal(heading).withStyle(ChatFormatting.GRAY), false);
        for (Metric metric : metrics) {
            String label = localizedMetric(source, metric);
            boolean configurationDisabled = metric == Metric.BEDROCK_BROKEN
                    && !RankBoardConfig.get().bedrockBreakLeaderboardEnabled;
            String toggleCommand = enabled
                    ? "/leaderboard displayfilter " + metric.command + " false"
                    : (configurationDisabled
                    ? "/leaderboard bedrock true"
                    : "/leaderboard displayfilter " + metric.command + " true");
            String tooltipKey = enabled ? "metric.toggle.disable_tooltip" :
                    (configurationDisabled ? "metric.toggle.enable_config_tooltip" : "metric.toggle.enable_tooltip");
            Component row = clickable("[" + label + "]", metric,
                    "/leaderboard display show all " + metric.command,
                    localized(source, "menu.tooltip.metric").replace("{0}", label))
                    .copy().append(Component.literal(" "))
                    .append(clickable(enabled ? "[-]" : "[+]", enabled ? ChatFormatting.RED : ChatFormatting.GREEN,
                            toggleCommand, localized(source, tooltipKey)));
            source.sendSuccess(() -> row, false);
        }
    }

    int metricDisplayStatus(CommandSourceStack source, Metric metric) {
        boolean enabled = LeaderboardState.get(source.getServer()).isMetricDisplayEnabled(metric);
        source.sendSuccess(() -> Component.literal(metric.label() + " 显示：" + (enabled ? "已开启" : "已禁用")), false);
        return enabled ? 1 : 0;
    }

    int setBotFilter(CommandSourceStack source, boolean enabled) {
        LeaderboardState.get(source.getServer()).setBotFilterEnabled(enabled);
        BoardService.refreshAll(source.getServer());
        source.sendSuccess(() -> Component.literal(enabled
                ? "排行榜已屏蔽 bot_ 前缀玩家。" : "排行榜已允许显示 bot_ 前缀玩家。"), true);
        return 1;
    }

    int botFilterStatus(CommandSourceStack source) {
        boolean enabled = LeaderboardState.get(source.getServer()).isBotFilterEnabled();
        source.sendSuccess(() -> Component.literal("bot_ 前缀屏蔽：" + (enabled ? "已开启" : "已关闭")), false);
        return enabled ? 1 : 0;
    }

    int setCustomFilter(CommandSourceStack source, boolean enabled) {
        LeaderboardState.get(source.getServer()).setCustomPlayerFilterEnabled(enabled);
        BoardService.refreshAll(source.getServer());
        source.sendSuccess(() -> Component.literal(enabled
                ? "排行榜已隐藏无法解析身份的历史玩家。" : "排行榜已允许显示 unknown_ 历史玩家。"), true);
        return 1;
    }

    int customFilterStatus(CommandSourceStack source) {
        boolean enabled = LeaderboardState.get(source.getServer()).isCustomPlayerFilterEnabled();
        source.sendSuccess(() -> Component.literal("未知历史玩家屏蔽：" + (enabled ? "已开启" : "已关闭")), false);
        return enabled ? 1 : 0;
    }

    int setOnlineFilter(CommandSourceStack source, boolean enabled) {
        LeaderboardState.get(source.getServer()).setOnlineOnly(enabled);
        BoardService.refreshAll(source.getServer());
        source.sendSuccess(() -> Component.literal(enabled
                ? "排行榜已仅显示当前在线玩家。" : "排行榜已恢复显示符合其他筛选条件的玩家。"), true);
        return 1;
    }

    int onlineFilterStatus(CommandSourceStack source) {
        boolean enabled = LeaderboardState.get(source.getServer()).isOnlineOnly();
        source.sendSuccess(() -> Component.literal("仅显示在线玩家：" + (enabled ? "已开启" : "已关闭")), false);
        return enabled ? 1 : 0;
    }

    int setRecipientFilter(CommandSourceStack source, String mode) {
        return setConfig(source, "scoreboard-recipient-filter", mode);
    }

    int recipientFilterStatus(CommandSourceStack source) {
        String mode = RankBoardConfig.get().recipientFilter.serialized;
        source.sendSuccess(() -> Component.literal("个人榜单接收过滤：" + mode
                + "；whitelist/blacklist 使用 config/rankboard/rankboard-whitelist.json。")
                .withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    int cacheStatus(CommandSourceStack source) {
        String status = StatReader.isChecking() ? "扫描中"
                : StatReader.isLoadedFromPersistentCacheOnly() ? "已从持久缓存加载（启动时未扫描）"
                : StatReader.isReady() ? "已完成" : "等待读取";
        source.sendSuccess(() -> Component.literal("历史统计缓存：" + status + "（" + StatReader.progress()
                        + "，扫描线程 " + StatReader.resolvedScanThreads() + "）")
                .withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    int reloadCache(CommandSourceStack source) {
        StatReader.startWarmup(source.getServer());
        source.sendSuccess(() -> Component.literal("已开始读取 world/stats/*.json 并重建历史统计缓存，当前进度 " + StatReader.progress() + "。")
                .withStyle(ChatFormatting.GRAY), true);
        return 1;
    }

    int cacheThreadsStatus(CommandSourceStack source) {
        int configured = RankBoardConfig.get().historyScanThreads;
        int resolved = StatReader.resolvedScanThreads();
        source.sendSuccess(() -> Component.literal("历史扫描线程：配置 " + configured + "，实际使用 " + resolved
                        + "（最多为逻辑处理器的 50%），总扫描上限 " + StatReader.effectiveScanRate() + " 文件/秒。")
                .withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    int setCacheThreads(CommandSourceStack source, int requested) {
        try {
            String saved = RankBoardConfig.set(source.getServer(), "history-scan-threads", Integer.toString(requested));
            int resolved = StatReader.resolvedScanThreads();
            source.sendSuccess(() -> Component.literal("历史扫描线程已保存为 " + saved + "，实际使用 " + resolved
                            + "（最多为逻辑处理器的 50%），总扫描上限 " + StatReader.effectiveScanRate()
                            + " 文件/秒；下次 /leaderboard cache reload 时生效。")
                    .withStyle(ChatFormatting.GREEN), true);
            return 1;
        } catch (IllegalArgumentException | java.io.IOException exception) {
            source.sendFailure(Component.literal("无法设置历史扫描线程：" + exception.getMessage()));
            return 0;
        }
    }

    int show(CommandSourceStack source, Period period, Metric metric, int limit) {
        try {
            if (!StatReader.isReady()) {
                source.sendSuccess(() -> Component.literal("权威扫描进行中（" + StatReader.progress()
                        + "），当前显示缓存预览，结果可能变化。").withStyle(ChatFormatting.YELLOW), false);
            }
            if (period != Period.ALL
                    && !LeaderboardState.get(source.getServer()).isPeriodComplete(period, metric)) {
                source.sendSuccess(() -> Component.literal(period.label + "统计为部分周期，从首次可信基线开始。")
                        .withStyle(ChatFormatting.YELLOW), false);
            }
            List<Entry> entries = entries(source.getServer(), period, metric);
            source.sendSuccess(() -> RankBoardColors.text("=== " + period.label + " " + metric.label() + " ===", metric), false);
            if (entries.isEmpty()) {
                source.sendSuccess(() -> Component.literal("没有可用于排行的玩家统计。 ").withStyle(ChatFormatting.GRAY), false);
                return 0;
            }
            long total = total(entries);
            source.sendSuccess(() -> Component.literal("总和 ").withStyle(ChatFormatting.GRAY)
                    .append(RankBoardColors.text(format(metric, total), metric)), false);
            for (int i = 0; i < Math.min(limit, entries.size()); i++) {
                Entry entry = entries.get(i);
                int rank = i + 1;
                source.sendSuccess(() -> Component.literal(rank + " ").withStyle(ChatFormatting.YELLOW)
                        .append(RankBoardColors.text(entry.name(), metric))
                        .append(Component.literal("  ").withStyle(ChatFormatting.GRAY))
                        .append(RankBoardColors.text(format(metric, entry.value()), metric)), false);
            }
            return entries.size();
        } catch (RuntimeException exception) {
            LOGGER.error("Failed to execute leaderboard command: period={}, metric={}", period.command, metric.command, exception);
            source.sendFailure(Component.literal("排行榜读取失败：" + exception.getClass().getSimpleName()
                    + (exception.getMessage() == null ? "" : " - " + exception.getMessage())));
            return 0;
        }
    }

    int exportRanking(CommandSourceStack source, Period period, Metric metric) {
        if (!LeaderboardState.get(source.getServer()).isMetricDisplayEnabled(metric)) {
            source.sendFailure(Component.literal(metric.label() + " 已被 OP 禁止显示，无法导出。"));
            return 0;
        }
        List<Entry> rows = entries(source.getServer(), period, metric);
        Path directory = RankBoardConfig.configDirectory(source.getServer()).resolve("exports");
        String timestamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").format(LocalDateTime.now());
        Path file = directory.resolve("rankboard-" + period.command + "-" + metric.command + "-" + timestamp + ".csv");
        try {
            Files.createDirectories(directory);
            try (var writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                // UTF-8 BOM lets common spreadsheet programs recognise Chinese text immediately.
                writer.write('\uFEFF');
                writer.write("排名,玩家名称,UUID,榜单,周期,数值,显示数值\r\n");
                for (int index = 0; index < rows.size(); index++) {
                    Entry entry = rows.get(index);
                    writer.write((index + 1) + "," + csv(entry.name()) + "," + entry.uuid() + ","
                            + csv(metric.label()) + "," + csv(period.label) + "," + entry.value() + ","
                            + csv(format(metric, entry.value())) + "\r\n");
                }
            }
            source.sendSuccess(() -> Component.literal("已导出 " + rows.size() + " 条排行榜数据："
                    + file.toAbsolutePath()).withStyle(ChatFormatting.GREEN), true);
            return rows.size();
        } catch (java.io.IOException exception) {
            source.sendFailure(Component.literal("导出排行榜失败：" + exception.getMessage()));
            LOGGER.error("Could not export {} {} ranking to {}", period.command, metric.command, file, exception);
            return 0;
        }
    }

    private static String csv(String value) {
        return '"' + value.replace("\"", "\"\"") + '"';
    }

    static List<Entry> entries(net.minecraft.server.MinecraftServer server, Period period, Metric metric) {
        try (var reads = LeaderboardReadScope.open(server)) {
            return LeaderboardReadScope.entries(server, period, metric, () -> readEntries(server, period, metric));
        }
    }

    private static List<Entry> readEntries(net.minecraft.server.MinecraftServer server, Period period, Metric metric) {
        LeaderboardState state = LeaderboardState.get(server);
        if (!state.isMetricDisplayEnabled(metric)) return List.of();
        state.rollPeriods(server);
        return StatReader.readAll(server, metric).stream()
                .filter(snapshot -> isIncluded(server, state, snapshot.uuid(), snapshot.name()))
                .filter(snapshot -> period == Period.ALL || state.hasBaseline(period, snapshot.uuid(), metric))
                .map(snapshot -> new Entry(snapshot.uuid(), snapshot.name(), Math.max(0,
                        snapshot.value(metric) - (period == Period.ALL ? 0 : state.getBaseline(period, snapshot.uuid(), metric)))))
                .sorted(Comparator.comparingLong(Entry::value).reversed().thenComparing(Entry::name))
                .toList();
    }

    static boolean isIncluded(net.minecraft.server.MinecraftServer server, LeaderboardState state,
                              java.util.UUID uuid, String name) {
        String normalized = name.toLowerCase(java.util.Locale.ROOT);
        return (!state.isWhitelistOnly() || PlayerDirectoryCompat.isAllowed(server, uuid, name))
                && (!state.isBotFilterEnabled() || !normalized.startsWith("bot_"))
                && (!state.isCustomPlayerFilterEnabled() || !normalized.startsWith("unknown_"))
                && (!state.isOnlineOnly() || server.getPlayerList().getPlayer(uuid) != null);
    }

    static String format(Metric metric, long value) {
        if (metric == Metric.PLAY_TIME || metric == Metric.AFK_TIME) return (value / 72000) + "h " + ((value / 1200) % 60) + "m";
        if (metric == Metric.ELYTRA_DISTANCE) return String.format(java.util.Locale.ROOT, "%.1f km", value / 100000.0);
        if (metric == Metric.DAMAGE_TAKEN || metric == Metric.DAMAGE_DEALT) {
            return String.format(java.util.Locale.ROOT, "%.1f", value / 10.0);
        }
        return Long.toString(value);
    }

    static long total(List<Entry> entries) {
        long total = 0;
        for (Entry entry : entries) {
            try {
                total = Math.addExact(total, entry.value());
            } catch (ArithmeticException ignored) {
                return Long.MAX_VALUE;
            }
        }
        return total;
    }

    public enum Metric {
        PLAY_TIME("playtime", "在线榜", ChatFormatting.AQUA, p -> StatCompat.custom(p, "PLAY_TIME")),
        PLACED("placed", "放置榜", ChatFormatting.DARK_AQUA, RankBoardMod::placed),
        MINED("mined", "挖掘榜", ChatFormatting.BLUE, RankBoardMod::mined),
        DEATHS("deaths", "死亡榜", ChatFormatting.DARK_RED, p -> StatCompat.custom(p, "DEATHS")),
        ELYTRA_DISTANCE("elytra", "飞行榜", ChatFormatting.LIGHT_PURPLE, p -> StatCompat.custom(p, "AVIATE_ONE_CM")),
        FOOD("food", "大胃王榜", ChatFormatting.GOLD, RankBoardMod::foodUsed),
        JUMPS("jumps", "跳跃榜", ChatFormatting.LIGHT_PURPLE, p -> StatCompat.custom(p, "JUMP")),
        KILLS("kills", "击杀榜", ChatFormatting.RED, p -> StatCompat.custom(p, "MOB_KILLS") + StatCompat.custom(p, "PLAYER_KILLS")),
        DAMAGE_TAKEN("damage", "受伤榜", ChatFormatting.RED, p -> StatCompat.custom(p, "DAMAGE_TAKEN")),
        DAMAGE_DEALT("dealt", "输出榜", ChatFormatting.GOLD, p -> StatCompat.custom(p, "DAMAGE_DEALT")),
        PVP_KILLS("pvp", "PvP榜", ChatFormatting.DARK_RED, p -> StatCompat.custom(p, "PLAYER_KILLS")),
        BREEDING("breeding", "繁殖榜", ChatFormatting.DARK_AQUA, p -> StatCompat.custom(p, "ANIMALS_BRED")),
        TRADES("trades", "交易榜", ChatFormatting.GREEN, p -> StatCompat.custom(p, "TRADED_WITH_VILLAGER")),
        FISHING("fishing", "钓鱼榜", ChatFormatting.DARK_BLUE, p -> StatCompat.custom(p, "FISH_CAUGHT")),
        DROPPED("dropped", "丢垃圾榜", ChatFormatting.DARK_GRAY, RankBoardMod::dropped),
        PICKED_UP("picked", "拾荒榜", ChatFormatting.GREEN, RankBoardMod::pickedUp),
        CRAFTED("crafted", "合成榜", ChatFormatting.GOLD, RankBoardMod::crafted),
        REDSTONE_PLACED("redstone", "红石大蛇榜", ChatFormatting.RED, RankBoardMod::redstonePlaced),
        AFK_TIME("afk", "摸鱼榜", ChatFormatting.AQUA, RankBoardMod::afkTime),
        BEDROCK_BROKEN("bedrock", "破基岩榜", ChatFormatting.BLUE, RankBoardMod::bedrockBroken);

        final String command;
        final String label;
        final ChatFormatting nameColor;
        final Counter counter;
        Metric(String command, String label, ChatFormatting nameColor, Counter counter) {
            this.command = command; this.label = label; this.nameColor = nameColor; this.counter = counter;
        }
        long read(ServerPlayer player) { return counter.read(player); }
        String label() { return RankBoardConfig.get().metricLabel(this); }
        boolean isCustomMetric() { return this == AFK_TIME || this == BEDROCK_BROKEN || this == ELYTRA_DISTANCE; }
    }

    public enum Period {
        DAILY("daily", "每日"), WEEKLY("weekly", "每周"), MONTHLY("monthly", "每月"), YEARLY("yearly", "每年"), ALL("all", "总计");
        final String command;
        final String label;
        Period(String command, String label) { this.command = command; this.label = label; }
        String key(LocalDate date) {
            return switch (this) {
                case DAILY -> date.toString();
                case WEEKLY -> date.get(WeekFields.ISO.weekBasedYear()) + "-W" + date.get(WeekFields.ISO.weekOfWeekBasedYear());
                case MONTHLY -> date.getYear() + "-" + date.getMonthValue();
                case YEARLY -> Integer.toString(date.getYear());
                case ALL -> "all";
            };
        }
    }

    private static long foodUsed(ServerPlayer player) { return LiveStatIndex.read(player, Metric.FOOD); }
    private static long mined(ServerPlayer player) { return LiveStatIndex.read(player, Metric.MINED); }
    private static long placed(ServerPlayer player) { return LiveStatIndex.read(player, Metric.PLACED); }
    private static long dropped(ServerPlayer player) { return LiveStatIndex.read(player, Metric.DROPPED); }
    private static long pickedUp(ServerPlayer player) { return LiveStatIndex.read(player, Metric.PICKED_UP); }
    private static long crafted(ServerPlayer player) { return LiveStatIndex.read(player, Metric.CRAFTED); }
    private static long redstonePlaced(ServerPlayer player) { return LiveStatIndex.read(player, Metric.REDSTONE_PLACED); }
    static boolean isRedstoneComponent(Item item) {
        String path = RegistryKeyCompat.path(BuiltInRegistries.ITEM, item);
        return REDSTONE_COMPONENTS.contains(path) || path.endsWith("_button") || path.endsWith("_pressure_plate")
                || path.endsWith("_door") || path.endsWith("_trapdoor") || path.endsWith("_fence_gate") || path.endsWith("_bulb");
    }

    private static long afkTime(ServerPlayer player) {
        return LeaderboardState.get(PlayerCompat.server(player)).customMetric(player.getUUID(), Metric.AFK_TIME);
    }
    private static long bedrockBroken(ServerPlayer player) {
        return LeaderboardState.get(PlayerCompat.server(player)).customMetric(player.getUUID(), Metric.BEDROCK_BROKEN);
    }
    @FunctionalInterface interface Counter { long read(ServerPlayer player); }
    record Entry(UUID uuid, String name, long value) { }
    private record ColorPreset(String key, String label, ChatFormatting formatting) {
        String hex() { return String.format(java.util.Locale.ROOT, "#%06X", RankBoardColors.colorValue(formatting)); }
    }
}
