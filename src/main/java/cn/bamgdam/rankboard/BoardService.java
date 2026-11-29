package cn.bamgdam.rankboard;

import net.minecraft.network.packet.s2c.play.ScoreboardDisplayS2CPacket;
import net.minecraft.network.packet.s2c.play.ScoreboardObjectiveUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ScoreboardScoreUpdateS2CPacket;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardCriterion;
import net.minecraft.scoreboard.ScoreHolder;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.ScoreAccess;
import net.minecraft.scoreboard.number.FixedNumberFormat;
import net.minecraft.scoreboard.number.NumberFormat;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.text.Style;
import net.minecraft.util.Formatting;

import java.util.HashMap;
import java.util.HashSet;
import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Maintains real vanilla objectives and controls each player's vanilla sidebar with packets. */
final class BoardService {
    private static final Map<UUID, Selection> SELECTIONS = new HashMap<>();
    private static final Map<UUID, RankBoardMod.Period> OVERVIEW_SELECTIONS = new HashMap<>();
    private static final Map<UUID, String> CLIENT_OBJECTIVES = new HashMap<>();
    private static final Map<UUID, SidebarUpdateState> CLIENT_UPDATES = new HashMap<>();
    private static final Map<UUID, Long> NEXT_CAROUSEL_AT = new HashMap<>();
    private static final Map<ActivityKey, Long> LAST_ACTIVITY_VALUES = new HashMap<>();
    private static final Map<RankBoardMod.Metric, ActivityRate> ACTIVITY_RATES = new EnumMap<>(RankBoardMod.Metric.class);
    private static Selection globalSelection;
    private static int fallbackPollTicks;
    private BoardService() { }

    static boolean canReceive(ServerPlayerEntity player) {
        RankBoardConfig.RecipientFilter filter = RankBoardConfig.get().recipientFilter;
        if (filter == RankBoardConfig.RecipientFilter.DISABLED) return true;
        if (filter == RankBoardConfig.RecipientFilter.FAKE_ONLY) return !PlayerCompat.isFake(player);
        boolean listed = RankBoardWhitelist.matches(PlayerCompat.server(player), player.getUuid(),
                player.getName().getString());
        return filter == RankBoardConfig.RecipientFilter.WHITELIST ? listed : !listed;
    }

    static void disconnect(ServerPlayerEntity player) {
        PlayerNameColors.disconnect(player);
        SELECTIONS.remove(player.getUuid());
        OVERVIEW_SELECTIONS.remove(player.getUuid());
        CLIENT_OBJECTIVES.remove(player.getUuid());
        CLIENT_UPDATES.remove(player.getUuid());
        NEXT_CAROUSEL_AT.remove(player.getUuid());
        LAST_ACTIVITY_VALUES.keySet().removeIf(key -> key.uuid.equals(player.getUuid()));
    }

    static void clearSessions() {
        SELECTIONS.clear();
        OVERVIEW_SELECTIONS.clear();
        CLIENT_OBJECTIVES.clear();
        CLIENT_UPDATES.clear();
        NEXT_CAROUSEL_AT.clear();
        LAST_ACTIVITY_VALUES.clear();
        ACTIVITY_RATES.clear();
        globalSelection = null;
        fallbackPollTicks = 0;
        LiveStatIndex.clearDirtyMetrics();
    }

    static int enable(ServerCommandSource source, RankBoardMod.Period period, RankBoardMod.Metric metric) {
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            OVERVIEW_SELECTIONS.remove(player.getUuid());
            return enable(source, player, period, metric);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException exception) {
            source.sendError(Text.literal(RankBoardMod.localized(source, "error.player_only")));
            return 0;
        } catch (RuntimeException exception) {
            RankBoardMod.LOGGER.error("Failed to display personal scoreboard: period={}, metric={}",
                    period.command, metric.command, exception);
            source.sendError(Text.literal(RankBoardMod.localized(source, "scoreboard.display_failed", describe(exception))));
            return 0;
        }
    }

    static int enable(ServerCommandSource source, ServerPlayerEntity player, RankBoardMod.Period period, RankBoardMod.Metric metric) {
        if (!LeaderboardState.get(PlayerCompat.server(player)).isMetricDisplayEnabled(metric)) {
            source.sendError(Text.literal(RankBoardMod.localized(source, "scoreboard.metric_disabled", RankBoardMod.localizedMetric(source, metric))));
            return 0;
        }
        try {
            OVERVIEW_SELECTIONS.remove(player.getUuid());
            SELECTIONS.put(player.getUuid(), new Selection(period, metric));
            NEXT_CAROUSEL_AT.remove(player.getUuid());
            LeaderboardState.get(PlayerCompat.server(player)).setBoardPreference(
                    player.getUuid(), period, metric, true, false);
            sendPrivate(player, period, metric);
            PlayerNameColors.refresh(player);
            if (RankBoardConfig.get().scoreboardSwitchMessageEnabled) {
                player.sendMessage(Text.literal(RankBoardLanguage.text(player, "scoreboard.displayed")), false);
            }
            return 1;
        } catch (RuntimeException exception) {
            RankBoardMod.LOGGER.error("Failed to display personal scoreboard: player={}, period={}, metric={}",
                    player.getName().getString(), period.command, metric.command, exception);
            source.sendError(Text.literal(RankBoardMod.localized(source, "scoreboard.display_failed", describe(exception))));
            return 0;
        }
    }

    static int disable(ServerCommandSource source) {
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            return disable(source, player);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException exception) {
            source.sendError(Text.literal(RankBoardMod.localized(source, "error.player_only")));
            return 0;
        }
    }

    static int disable(ServerCommandSource source, ServerPlayerEntity player) {
        SELECTIONS.remove(player.getUuid());
        OVERVIEW_SELECTIONS.remove(player.getUuid());
        NEXT_CAROUSEL_AT.remove(player.getUuid());
        LeaderboardState.get(PlayerCompat.server(player)).disableBoard(player.getUuid());
        removePrivateObjective(player);
        player.networkHandler.sendPacket(new ScoreboardDisplayS2CPacket(ScoreboardDisplaySlot.SIDEBAR, null));
        PlayerNameColors.refresh(player);
        String closedMessage = player == source.getEntity()
                ? RankBoardMod.localized(source, "scoreboard.disabled_self")
                : RankBoardMod.localized(source, "scoreboard.disabled_other", player.getName().getString());
        source.sendFeedback(() -> Text.literal(closedMessage), false);
        return 1;
    }

    static int enable(ServerCommandSource source) {
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            MinecraftServer server = PlayerCompat.server(player);
            LeaderboardState state = LeaderboardState.get(server);
            LeaderboardState.BoardPreference preference = state.boardPreference(player.getUuid());
            if (preference == null) {
                preference = new LeaderboardState.BoardPreference(
                        RankBoardMod.Period.ALL, RankBoardMod.Metric.PLAY_TIME, false, false, false);
            }
            if (preference.overview()) {
                SELECTIONS.remove(player.getUuid());
                NEXT_CAROUSEL_AT.remove(player.getUuid());
                OVERVIEW_SELECTIONS.put(player.getUuid(), preference.period());
                state.setOverviewPreference(player.getUuid(), preference.period(), true);
                sendOverview(player, preference.period());
            } else {
                RankBoardMod.Metric metric = preference.metric();
                if (!state.isMetricDisplayEnabled(metric)) {
                    metric = firstEnabledMetric(state);
                    if (metric == null) {
                        source.sendError(Text.literal(RankBoardMod.localized(source, "scoreboard.all_disabled")));
                        return 0;
                    }
                }
                OVERVIEW_SELECTIONS.remove(player.getUuid());
                Selection selection = new Selection(preference.period(), metric);
                SELECTIONS.put(player.getUuid(), selection);
                boolean carousel = preference.carousel() && RankBoardConfig.get().carouselEnabled;
                state.setBoardPreference(player.getUuid(), selection.period, selection.metric, true, carousel);
                if (carousel) scheduleCarousel(player.getUuid()); else NEXT_CAROUSEL_AT.remove(player.getUuid());
                sendPrivate(player, selection.period, selection.metric);
            }
            PlayerNameColors.refresh(player);
            source.sendFeedback(() -> Text.literal(RankBoardMod.localized(source, "scoreboard.restored")), false);
            return 1;
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException exception) {
            source.sendError(Text.literal(RankBoardMod.localized(source, "error.player_only")));
            return 0;
        } catch (RuntimeException exception) {
            source.sendError(Text.literal(RankBoardMod.localized(source, "scoreboard.open_failed", describe(exception))));
            return 0;
        }
    }

    static void restore(ServerPlayerEntity player) {
        if (!canReceive(player) || !RankBoardConfig.get().restoreBoardOnJoin || !StatReader.isReady()) return;
        LeaderboardState state = LeaderboardState.get(PlayerCompat.server(player));
        LeaderboardState.BoardPreference preference = state.boardPreference(player.getUuid());
        if (preference == null || !preference.enabled()) return;
        if (preference.overview()) {
            String objectiveName = "rbo_" + preference.period().command;
            boolean alreadyRestored = preference.period().equals(OVERVIEW_SELECTIONS.get(player.getUuid()))
                    && objectiveName.equals(CLIENT_OBJECTIVES.get(player.getUuid()));
            OVERVIEW_SELECTIONS.put(player.getUuid(), preference.period());
            try { if (!alreadyRestored) sendOverview(player, preference.period()); }
            catch (RuntimeException exception) {
                RankBoardMod.LOGGER.warn("Could not restore overview for {}", player.getName().getString(), exception);
            }
            PlayerNameColors.refresh(player);
            return;
        }
        if (!state.isMetricDisplayEnabled(preference.metric())) return;
        Selection selection = new Selection(preference.period(), preference.metric());
        boolean alreadyRestored = selection.equals(SELECTIONS.get(player.getUuid()))
                && objectiveName(preference.period(), preference.metric(), true)
                .equals(CLIENT_OBJECTIVES.get(player.getUuid()));
        SELECTIONS.put(player.getUuid(), selection);
        if (preference.carousel() && RankBoardConfig.get().carouselEnabled) scheduleCarousel(player.getUuid());
        try { if (!alreadyRestored) sendPrivate(player, selection.period, selection.metric); }
        catch (RuntimeException exception) {
            RankBoardMod.LOGGER.warn("Could not restore scoreboard for {}", player.getName().getString(), exception);
        }
        PlayerNameColors.refresh(player);
    }

    static void restoreGlobal(MinecraftServer server) {
        LeaderboardState state = LeaderboardState.get(server);
        LeaderboardState.BoardPreference preference = state.globalBoardPreference();
        if (preference == null || !preference.enabled() || !state.isMetricDisplayEnabled(preference.metric())) return;
        globalSelection = new Selection(preference.period(), preference.metric());
        ScoreboardObjective objective = syncObjective(server, globalSelection.period, globalSelection.metric, false);
        server.getScoreboard().setObjectiveSlot(ScoreboardDisplaySlot.SIDEBAR, objective);
    }

    static int setCarousel(ServerCommandSource source, boolean enabled) {
        if (!RankBoardConfig.get().carouselEnabled) {
            source.sendError(Text.literal(RankBoardMod.localized(source, "carousel.config_disabled")));
            return 0;
        }
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            OVERVIEW_SELECTIONS.remove(player.getUuid());
            LeaderboardState state = LeaderboardState.get(source.getServer());
            LeaderboardState.BoardPreference stored = state.boardPreference(player.getUuid());
            Selection selection = SELECTIONS.get(player.getUuid());
            if (selection == null && stored != null) selection = new Selection(stored.period(), stored.metric());
            if (selection == null) selection = new Selection(RankBoardMod.Period.ALL, RankBoardMod.Metric.PLAY_TIME);
            SELECTIONS.put(player.getUuid(), selection);
            state.setBoardPreference(player.getUuid(), selection.period, selection.metric, true, enabled);
            if (enabled) scheduleCarousel(player.getUuid()); else NEXT_CAROUSEL_AT.remove(player.getUuid());
            sendPrivate(player, selection.period, selection.metric);
            PlayerNameColors.refresh(player);
            int seconds = RankBoardConfig.get().carouselIntervalSeconds;
            String carouselMessage = RankBoardMod.localized(source,
                    enabled ? "carousel.enabled" : "carousel.disabled", seconds);
            source.sendFeedback(() -> Text.literal(carouselMessage), false);
            return 1;
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException exception) {
            source.sendError(Text.literal(RankBoardMod.localized(source, "error.player_only")));
            return 0;
        }
    }

    static int carouselStatus(ServerCommandSource source) {
        try {
            UUID uuid = source.getPlayerOrThrow().getUuid();
            LeaderboardState.BoardPreference preference = LeaderboardState.get(source.getServer()).boardPreference(uuid);
            boolean enabled = preference != null && preference.carousel();
            String carouselStatus = RankBoardMod.localized(source, "carousel.status",
                    RankBoardMod.localized(source, enabled ? "foreign.status.enabled" : "foreign.status.disabled"),
                    RankBoardConfig.get().carouselIntervalSeconds,
                    preference == null ? RankBoardMod.localized(source, "period.all")
                            : RankBoardMod.localizedPeriod(source, preference.period()),
                    preference == null ? RankBoardMod.localized(source, "metric.playtime")
                            : RankBoardMod.localizedMetric(source, preference.metric()));
            source.sendFeedback(() -> Text.literal(carouselStatus), false);
            return enabled ? 1 : 0;
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException exception) {
            source.sendError(Text.literal(RankBoardMod.localized(source, "error.player_only")));
            return 0;
        }
    }

    static void tickCarousel(MinecraftServer server) {
        if (!StatReader.isReady() || !RankBoardConfig.get().carouselEnabled) return;
        long now = System.currentTimeMillis();
        LeaderboardState state = LeaderboardState.get(server);
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (!canReceive(player)) continue;
            LeaderboardState.BoardPreference preference = state.boardPreference(player.getUuid());
            if (preference == null || !preference.enabled() || !preference.carousel()) continue;
            long due = NEXT_CAROUSEL_AT.computeIfAbsent(player.getUuid(), ignored -> carouselDeadline());
            if (now < due) continue;
            RankBoardMod.Metric next = nextMetric(state, preference.metric());
            Selection selection = new Selection(preference.period(), next);
            SELECTIONS.put(player.getUuid(), selection);
            state.setBoardPreference(player.getUuid(), selection.period, selection.metric, true, true);
            NEXT_CAROUSEL_AT.put(player.getUuid(), carouselDeadline());
            try { sendPrivate(player, selection.period, selection.metric); }
            catch (RuntimeException exception) {
                RankBoardMod.LOGGER.warn("Could not rotate scoreboard for {}", player.getName().getString(), exception);
            }
            PlayerNameColors.refresh(player);
        }
    }

    /** Event-driven live updates when StatHandlerMixin is active; throttled polling fallback otherwise. */
    static void tickActivity(MinecraftServer server) {
        try (var reads = LeaderboardReadScope.open(server)) {
            tickActivityScoped(server);
        }
    }

    private static void tickActivityScoped(MinecraftServer server) {
        RankBoardConfig config = RankBoardConfig.get();
        if (!StatReader.isReady() || !config.scoreboardLiveUpdateEnabled
                || (SELECTIONS.isEmpty() && OVERVIEW_SELECTIONS.isEmpty())) {
            LiveStatIndex.clearDirtyMetrics();
            return;
        }
        int activeMask = 0;
        if (!OVERVIEW_SELECTIONS.isEmpty()) {
            activeMask = -1;
        } else {
            for (Selection selection : SELECTIONS.values()) activeMask |= 1 << selection.metric.ordinal();
        }
        long now = System.currentTimeMillis();
        boolean refreshed = false;
        if (LiveStatIndex.isTracking(server)) {
            int dirty = LiveStatIndex.consumeDirtyMetrics() & activeMask;
            if (dirty == 0) return;
            RankBoardMod.Metric[] metrics = RankBoardMod.Metric.values();
            while (dirty != 0) {
                int bit = Integer.numberOfTrailingZeros(dirty);
                dirty &= dirty - 1;
                RankBoardMod.Metric metric = metrics[bit];
                ActivityRate rate = ACTIVITY_RATES.computeIfAbsent(metric, ignored -> new ActivityRate());
                if (rate.shouldSend(now, config.scoreboardLiveUpdateWindowSeconds * 1000L,
                        config.scoreboardLiveUpdateThreshold, config.scoreboardLiveUpdateThrottleSeconds * 1000L)) {
                    refreshMetric(server, metric);
                    refreshed = true;
                }
            }
        } else {
            if (++fallbackPollTicks < 20) return;
            fallbackPollTicks = 0;
            Set<RankBoardMod.Metric> changedMetrics = new HashSet<>();
            RankBoardMod.Metric[] metrics = RankBoardMod.Metric.values();
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                int remaining = activeMask;
                while (remaining != 0) {
                    int bit = Integer.numberOfTrailingZeros(remaining);
                    remaining &= remaining - 1;
                    if (bit >= metrics.length) break;
                    RankBoardMod.Metric metric = metrics[bit];
                    long value;
                    try { value = LeaderboardReadScope.read(player, metric); }
                    catch (RuntimeException exception) { continue; }
                    ActivityKey key = new ActivityKey(player.getUuid(), metric);
                    Long previous = LAST_ACTIVITY_VALUES.put(key, value);
                    if (previous == null || previous == value) continue;
                    changedMetrics.add(metric);
                }
            }
            for (RankBoardMod.Metric metric : changedMetrics) {
                ActivityRate rate = ACTIVITY_RATES.computeIfAbsent(metric, ignored -> new ActivityRate());
                if (rate.shouldSend(now, config.scoreboardLiveUpdateWindowSeconds * 1000L,
                        config.scoreboardLiveUpdateThreshold, config.scoreboardLiveUpdateThrottleSeconds * 1000L)) {
                    refreshMetric(server, metric);
                    refreshed = true;
                }
            }
        }
        if (refreshed && !OVERVIEW_SELECTIONS.isEmpty()) {
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                RankBoardMod.Period period = OVERVIEW_SELECTIONS.get(player.getUuid());
                if (period != null) sendOverview(player, period);
            }
        }
    }

    private static void refreshMetric(MinecraftServer server, RankBoardMod.Metric metric) {
        if (!StatReader.isReady()) return;
        LeaderboardState state = LeaderboardState.get(server);
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (!canReceive(player)) continue;
            Selection selection = SELECTIONS.get(player.getUuid());
            if (selection == null || selection.metric != metric) continue;
            if (!state.isMetricDisplayEnabled(metric)) {
                disableSilently(player);
                continue;
            }
            // Build the objective with this player's language before sending the update.
            // A single server may have players using different language packs, so sharing
            // a prebuilt objective here would reintroduce untranslated titles on refresh.
            ScoreboardObjective objective = syncObjective(server, selection.period, selection.metric, true, false, player);
            sendPackets(player, objective, RankBoardMod.entries(server, selection.period, metric), metric);
        }
    }

    static void refreshAll(MinecraftServer server) {
        try (var reads = LeaderboardReadScope.open(server)) {
            refreshAllScoped(server);
        }
    }

    private static void refreshAllScoped(MinecraftServer server) {
        if (!StatReader.isReady()) return;
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (!canReceive(player)) {
                removePrivateObjective(player);
                player.networkHandler.sendPacket(new ScoreboardDisplayS2CPacket(ScoreboardDisplaySlot.SIDEBAR, null));
                continue;
            }
            RankBoardMod.Period overviewPeriod = OVERVIEW_SELECTIONS.get(player.getUuid());
            if (overviewPeriod != null) sendOverview(player, overviewPeriod);
            Selection selection = SELECTIONS.get(player.getUuid());
            if (selection == null) continue;
            if (!LeaderboardState.get(server).isMetricDisplayEnabled(selection.metric)) {
                disableSilently(player);
                continue;
            }
            ScoreboardObjective objective = syncObjective(server, selection.period, selection.metric, true, false, player);
            sendPackets(player, objective, RankBoardMod.entries(server, selection.period, selection.metric), selection.metric);
        }
        if (globalSelection != null) {
            if (!LeaderboardState.get(server).isMetricDisplayEnabled(globalSelection.metric)) {
                server.getScoreboard().setObjectiveSlot(ScoreboardDisplaySlot.SIDEBAR, null);
                globalSelection = null;
                LeaderboardState.get(server).clearGlobalBoardPreference();
                return;
            }
            ScoreboardObjective objective = syncObjective(server, globalSelection.period, globalSelection.metric, false);
            server.getScoreboard().setObjectiveSlot(ScoreboardDisplaySlot.SIDEBAR, objective);
        }
    }

    private static void sendPrivate(ServerPlayerEntity player, RankBoardMod.Period period, RankBoardMod.Metric metric) {
        try (var reads = LeaderboardReadScope.open(PlayerCompat.server(player))) {
            sendPrivateScoped(player, period, metric);
        }
    }

    private static void sendPrivateScoped(ServerPlayerEntity player, RankBoardMod.Period period, RankBoardMod.Metric metric) {
        if (!canReceive(player)) return;
        LeaderboardState.BoardPreference preference = LeaderboardState.get(PlayerCompat.server(player))
                .boardPreference(player.getUuid());
        boolean carousel = preference != null && preference.carousel();
        ScoreboardObjective objective = syncObjective(PlayerCompat.server(player), period, metric, true, carousel, player);
        sendPackets(player, objective, RankBoardMod.entries(PlayerCompat.server(player), period, metric), metric);
        player.networkHandler.sendPacket(new ScoreboardDisplayS2CPacket(ScoreboardDisplaySlot.SIDEBAR, objective));
    }

    static int enableOverview(ServerCommandSource source, RankBoardMod.Period period) {
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            SELECTIONS.remove(player.getUuid());
            NEXT_CAROUSEL_AT.remove(player.getUuid());
            OVERVIEW_SELECTIONS.put(player.getUuid(), period);
            LeaderboardState.get(PlayerCompat.server(player)).setOverviewPreference(player.getUuid(), period, true);
            sendOverview(player, period);
            PlayerNameColors.refresh(player);
            return 1;
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException exception) {
            source.sendError(Text.literal(RankBoardMod.localized(source, "error.player_only")));
            return 0;
        }
    }

    private static void sendOverview(ServerPlayerEntity player, RankBoardMod.Period period) {
        if (!canReceive(player)) return;
        MinecraftServer server = PlayerCompat.server(player);
        LeaderboardState state = LeaderboardState.get(server);
        Scoreboard scoreboard = server.getScoreboard();
        String name = "rbo_" + period.command;
        ScoreboardObjective objective = scoreboard.getNullableObjective(name);
        String periodLabel = RankBoardMod.localizedPeriod(player, period);
        String partialLabel = RankBoardLanguage.text(player, "scoreboard.partial");
        Text title = Text.literal(periodLabel
                + (period != RankBoardMod.Period.ALL && !state.isPeriodComplete(period) ? " (" + partialLabel + ")" : "")
                + " " + RankBoardLanguage.text(player, "scoreboard.my_overview"));
        if (objective == null) {
            objective = scoreboard.addObjective(name, ScoreboardCriterion.DUMMY, title,
                    ScoreboardCriterion.RenderType.INTEGER, false, null);
        } else if (!objective.getDisplayName().equals(title)) {
            objective.setDisplayName(title);
        }
        List<ScoreboardScoreUpdateS2CPacket> updates = new java.util.ArrayList<>();
        for (RankBoardMod.Metric metric : RankBoardMod.Metric.values()) {
            if (!state.isMetricDisplayEnabled(metric)) continue;
            long raw = LeaderboardReadScope.read(player, metric);
            long value = period == RankBoardMod.Period.ALL
                    ? raw : Math.max(0L, raw - state.getBaseline(period, player.getUuid(), metric));
            if (!RankBoardConfig.get().clientScoreboardShowZero && value == 0L) continue;
            int score = scoreboardValue(metric, value);
            updates.add(new ScoreboardScoreUpdateS2CPacket(
                    RankBoardMod.localizedMetric(player, metric), name, score, Optional.empty(), scoreboardFormat(metric, value)));
        }
        sendSidebarUpdate(player, objective, updates);
    }

    private static void sendPackets(ServerPlayerEntity player, ScoreboardObjective objective,
                                    List<RankBoardMod.Entry> entries, RankBoardMod.Metric metric) {
        List<RankBoardMod.Entry> visibleEntries = RankBoardConfig.get().clientScoreboardShowZero
                ? entries : entries.stream().filter(entry -> entry.value() != 0L).toList();
        Map<UUID, ServerPlayerEntity> onlinePlayers = new HashMap<>();
        for (ServerPlayerEntity onlinePlayer : PlayerCompat.server(player).getPlayerManager().getPlayerList()) {
            onlinePlayers.put(onlinePlayer.getUuid(), onlinePlayer);
        }
        List<ScoreboardScoreUpdateS2CPacket> updates = new java.util.ArrayList<>();
        long total = RankBoardMod.total(entries);
        int totalValue = scoreboardValue(metric, total);
        updates.add(new ScoreboardScoreUpdateS2CPacket(
                RankBoardLanguage.text(player, "scoreboard.total"), objective.getName(), totalValue, Optional.empty(), scoreboardFormat(metric, total)));
        for (int i = 0; i < Math.min(14, visibleEntries.size()); i++) {
            RankBoardMod.Entry entry = visibleEntries.get(i);
            int value = scoreboardValue(metric, entry.value());
            Optional<Text> displayName = Optional.empty();
            ServerPlayerEntity entryPlayer = onlinePlayers.get(entry.uuid());
            // Scoreboard holders for online players must use the current profile
            // name, never a historical cache value from before a rename.
            String scoreHolder = entryPlayer == null ? entry.name() : ProfileCompat.name(entryPlayer.getGameProfile());
            Selection entrySelection = entryPlayer == null ? null : SELECTIONS.get(entryPlayer.getUuid());
            if (RankBoardConfig.get().nameColorMode != RankBoardConfig.NameColorMode.DISABLED
                    && entryPlayer != null && entrySelection != null) {
                LeaderboardState.BoardPreference entryPreference = LeaderboardState.get(PlayerCompat.server(player))
                        .boardPreference(entryPlayer.getUuid());
                boolean entryCarousel = entryPreference != null && entryPreference.carousel();
                displayName = Optional.of(RankBoardColors.text(scoreHolder, entrySelection.metric, entryCarousel));
            }
            updates.add(new ScoreboardScoreUpdateS2CPacket(
                    scoreHolder, objective.getName(), value, displayName, scoreboardFormat(metric, entry.value())));
        }
        sendSidebarUpdate(player, objective, updates);
    }

    private static void sendSidebarUpdate(ServerPlayerEntity player, ScoreboardObjective objective,
                                          List<ScoreboardScoreUpdateS2CPacket> updates) {
        CLIENT_UPDATES.computeIfAbsent(player.getUuid(), uuid -> new SidebarUpdateState())
                .refresh(objective, updates, packet -> player.networkHandler.sendPacket(packet));
        CLIENT_OBJECTIVES.put(player.getUuid(), objective.getName());
    }

    static int writeVanilla(ServerCommandSource source, RankBoardMod.Period period, RankBoardMod.Metric metric) {
        try {
            if (!LeaderboardState.get(source.getServer()).isMetricDisplayEnabled(metric)) {
                source.sendError(Text.literal(RankBoardMod.localized(source, "scoreboard.metric_disabled",
                        RankBoardMod.localizedMetric(source, metric))));
                return 0;
            }
            Scoreboard scoreboard = source.getServer().getScoreboard();
            ScoreboardObjective objective = syncObjective(source.getServer(), period, metric, false);
            scoreboard.setObjectiveSlot(ScoreboardDisplaySlot.SIDEBAR, objective);
            globalSelection = new Selection(period, metric);
            LeaderboardState.get(source.getServer()).setGlobalBoardPreference(period, metric);
            source.sendFeedback(() -> Text.literal(RankBoardMod.localized(source, "scoreboard.global_updated", objective.getName())), true);
            return 1;
        } catch (RuntimeException exception) {
            RankBoardMod.LOGGER.error("Failed to display global scoreboard: period={}, metric={}",
                    period.command, metric.command, exception);
            source.sendError(Text.literal(RankBoardMod.localized(source, "scoreboard.global_failed", describe(exception))));
            return 0;
        }
    }

    static int clearVanilla(ServerCommandSource source) {
        source.getServer().getScoreboard().setObjectiveSlot(ScoreboardDisplaySlot.SIDEBAR, null);
        globalSelection = null;
        LeaderboardState.get(source.getServer()).clearGlobalBoardPreference();
        source.sendFeedback(() -> Text.literal(RankBoardMod.localized(source, "scoreboard.global_closed")), true);
        return 1;
    }

    static int clearForeignScoreboards(ServerCommandSource source) {
        List<String> closed = clearForeignScoreboardDisplays(source.getServer());
        restoreGlobalDisplay(source.getServer());
        if (closed.isEmpty()) {
            source.sendFeedback(() -> Text.literal(RankBoardMod.localized(source, "foreign.none")), false);
            return 0;
        }
        source.sendFeedback(() -> Text.literal(RankBoardMod.localized(source, "foreign.closed", closed.size(), String.join("，", closed))), true);
        return closed.size();
    }

    static int setForeignScoreboardBlocking(ServerCommandSource source, boolean enabled) {
        try {
            RankBoardConfig.set(source.getServer(), "foreign-scoreboard-blocking-mode",
                    enabled ? "enabled" : "disabled");
            int closed = enabled ? clearForeignScoreboardDisplays(source.getServer()).size() : 0;
            if (enabled) restoreGlobalDisplay(source.getServer());
            source.sendFeedback(() -> Text.literal(RankBoardMod.localized(source,
                    enabled ? "foreign.enabled" : "foreign.disabled", closed)), true);
            return 1;
        } catch (java.io.IOException exception) {
            source.sendError(Text.literal(RankBoardMod.localized(source, "foreign.save_failed", exception.getMessage())));
            return 0;
        }
    }

    static int foreignScoreboardBlockingStatus(ServerCommandSource source) {
        String status = switch (RankBoardConfig.get().foreignScoreboardPolicy) {
            case ASK -> RankBoardMod.localized(source, "foreign.status.ask");
            case ENABLED -> RankBoardMod.localized(source, "foreign.status.enabled");
            case DISABLED -> RankBoardMod.localized(source, "foreign.status.disabled");
        };
        String message = RankBoardMod.localized(source, "foreign.status", status);
        source.sendFeedback(() -> Text.literal(message), false);
        return 1;
    }

    static void sendForeignScoreboardPrompt(ServerCommandSource source) {
        if (!CommandPermissionCompat.has(source, 2)
                || RankBoardConfig.get().foreignScoreboardPolicy != RankBoardConfig.ForeignScoreboardPolicy.ASK) return;
        Text prompt = Text.literal(RankBoardMod.localized(source, "foreign.prompt")).formatted(Formatting.GRAY)
                .copy().append(Text.literal("[" + RankBoardMod.localized(source, "foreign.enable") + "]").setStyle(TextCompat.suggest(
                        Style.EMPTY.withColor(Formatting.GREEN),
                        "/leaderboard scoreboard blocking true", Text.literal(RankBoardMod.localized(source, "foreign.fill_enable")))))
                .append(Text.literal(" "))
                .append(Text.literal("[" + RankBoardMod.localized(source, "foreign.disable") + "]").setStyle(TextCompat.suggest(
                        Style.EMPTY.withColor(Formatting.RED),
                        "/leaderboard scoreboard blocking false", Text.literal(RankBoardMod.localized(source, "foreign.fill_disable")))));
        source.sendFeedback(() -> prompt, false);
    }

    static void enforceForeignScoreboardPolicy(MinecraftServer server) {
        if (RankBoardConfig.get().foreignScoreboardPolicy != RankBoardConfig.ForeignScoreboardPolicy.ENABLED) return;
        List<String> closed = clearForeignScoreboardDisplays(server);
        restoreGlobalDisplay(server);
        if (!closed.isEmpty()) RankBoardMod.LOGGER.info("Closed foreign scoreboard display slots: {}", closed);
    }

    private static List<String> clearForeignScoreboardDisplays(MinecraftServer server) {
        Scoreboard scoreboard = server.getScoreboard();
        List<String> closed = new java.util.ArrayList<>();
        for (ScoreboardDisplaySlot slot : ScoreboardDisplaySlot.values()) {
            ScoreboardObjective objective = scoreboard.getObjectiveForSlot(slot);
            if (objective == null || isRankBoardObjective(objective)) continue;
            closed.add(slot.asString() + "=" + objective.getName());
            scoreboard.setObjectiveSlot(slot, null);
        }
        return closed;
    }

    private static void restoreGlobalDisplay(MinecraftServer server) {
        if (globalSelection != null) {
            ScoreboardObjective objective = syncObjective(server, globalSelection.period, globalSelection.metric, false);
            server.getScoreboard().setObjectiveSlot(ScoreboardDisplaySlot.SIDEBAR, objective);
        }
    }

    private static ScoreboardObjective syncObjective(MinecraftServer server, RankBoardMod.Period period,
                                                      RankBoardMod.Metric metric, boolean personal) {
        return syncObjective(server, period, metric, personal, false);
    }

    private static ScoreboardObjective syncObjective(MinecraftServer server, RankBoardMod.Period period,
                                                      RankBoardMod.Metric metric, boolean personal, boolean carousel) {
        return syncObjective(server, period, metric, personal, carousel, null);
    }

    private static ScoreboardObjective syncObjective(MinecraftServer server, RankBoardMod.Period period,
                                                      RankBoardMod.Metric metric, boolean personal, boolean carousel,
                                                      ServerPlayerEntity localePlayer) {
        String name = objectiveName(period, metric, personal);
        Scoreboard scoreboard = server.getScoreboard();
        ScoreboardObjective objective = scoreboard.getNullableObjective(name);
        String unit = (metric == RankBoardMod.Metric.PLAY_TIME || metric == RankBoardMod.Metric.AFK_TIME)
                ? (localePlayer == null ? "（h）" : RankBoardLanguage.text(localePlayer, "scoreboard.hours"))
                : metric == RankBoardMod.Metric.ELYTRA_DISTANCE
                ? (localePlayer == null ? "（km）" : RankBoardLanguage.text(localePlayer, "scoreboard.km")) : "";
        boolean partialPeriod = period != RankBoardMod.Period.ALL
                && !LeaderboardState.get(server).isPeriodComplete(period, metric);
        String periodLabel = localePlayer == null ? period.label : RankBoardMod.localizedPeriod(localePlayer, period);
        String metricLabel = localePlayer == null ? metric.label() : RankBoardMod.localizedMetric(localePlayer, metric);
        String partialLabel = localePlayer == null ? "部分" : RankBoardLanguage.text(localePlayer, "scoreboard.partial");
        Text title = Text.literal(periodLabel + (partialPeriod ? " (" + partialLabel + ")" : "")
                + " " + metricLabel + unit);
        if (RankBoardConfig.get().scoreboardTitleColorEnabled) {
            title = title.copy().styled(style -> style.withColor(RankBoardColors.renderedRgb(metric, carousel)));
        }
        if (objective == null) {
            objective = scoreboard.addObjective(name, ScoreboardCriterion.DUMMY, title,
                    ScoreboardCriterion.RenderType.INTEGER, false, null);
        } else if (!objective.getDisplayName().equals(title)) {
            objective.setDisplayName(title);
        }

        List<RankBoardMod.Entry> entries = RankBoardMod.entries(server, period, metric);
        long total = RankBoardMod.total(entries);
        int totalValue = scoreboardValue(metric, total);
        String totalHolder = localePlayer == null ? "总和" : RankBoardLanguage.text(localePlayer, "scoreboard.total");
        Set<String> currentHolders = new HashSet<>();
        currentHolders.add(totalHolder);
        entries.forEach(entry -> currentHolders.add(entry.name()));
        for (ScoreHolder holder : List.copyOf(scoreboard.getKnownScoreHolders())) {
            if (!currentHolders.contains(holder.getNameForScoreboard()) && scoreboard.getScore(holder, objective) != null)
                scoreboard.removeScore(holder, objective);
        }
        updateScore(scoreboard, objective, totalHolder, totalValue, scoreboardFormat(metric, total).orElse(null));
        for (RankBoardMod.Entry entry : entries) {
            int value = scoreboardValue(metric, entry.value());
            updateScore(scoreboard, objective, entry.name(), value, scoreboardFormat(metric, entry.value()).orElse(null));
        }
        return objective;
    }

    private static int clamp(long value) { return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, value)); }
    private static int scoreboardValue(RankBoardMod.Metric metric, long value) {
        return clamp(metric == RankBoardMod.Metric.PLAY_TIME || metric == RankBoardMod.Metric.AFK_TIME
                ? value / 72_000L : value);
    }
    private static void updateScore(Scoreboard scoreboard, ScoreboardObjective objective, String name,
                                    int value, NumberFormat format) {
        ScoreHolder holder = ScoreHolder.fromName(name);
        var previous = scoreboard.getScore(holder, objective);
        boolean valueChanged = previous == null || previous.getScore() != value;
        NumberFormat previousFormat = previous == null ? null : previous.getNumberFormat();
        boolean formatChanged = previous == null || (previousFormat == null) != (format == null)
                || (format != null && previousFormat != null && !previousFormat.format(value).equals(format.format(value)));
        if (!valueChanged && !formatChanged) return;
        ScoreAccess score = scoreboard.getOrCreateScore(holder, objective, true);
        if (valueChanged) score.setScore(value);
        if (formatChanged) score.setNumberFormat(format);
    }
    private static Optional<NumberFormat> scoreboardFormat(RankBoardMod.Metric metric, long value) {
        if (metric == RankBoardMod.Metric.PLAY_TIME || metric == RankBoardMod.Metric.AFK_TIME) {
            return Optional.of(new FixedNumberFormat(Text.literal(scoreboardValue(metric, value) + "h").formatted(Formatting.RED)));
        }
        if (metric == RankBoardMod.Metric.ELYTRA_DISTANCE) {
            return Optional.of(new FixedNumberFormat(Text.literal(String.format(java.util.Locale.ROOT,
                    "%.1f km", value / 100000.0)).formatted(Formatting.RED)));
        }
        return Optional.empty();
    }
    private static String describe(RuntimeException exception) {
        return exception.getClass().getSimpleName()
                + (exception.getMessage() == null ? "" : " - " + exception.getMessage());
    }
    private static void removePrivateObjective(ServerPlayerEntity player) {
        CLIENT_UPDATES.remove(player.getUuid());
        String oldName = CLIENT_OBJECTIVES.remove(player.getUuid());
        if (oldName == null) return;
        ScoreboardObjective oldObjective = PlayerCompat.server(player).getScoreboard().getNullableObjective(oldName);
        if (oldObjective != null) {
            player.networkHandler.sendPacket(new ScoreboardObjectiveUpdateS2CPacket(
                    oldObjective, ScoreboardObjectiveUpdateS2CPacket.REMOVE_MODE));
        }
    }
    private static void disableSilently(ServerPlayerEntity player) {
        SELECTIONS.remove(player.getUuid());
        OVERVIEW_SELECTIONS.remove(player.getUuid());
        NEXT_CAROUSEL_AT.remove(player.getUuid());
        LeaderboardState.get(PlayerCompat.server(player)).disableBoard(player.getUuid());
        removePrivateObjective(player);
        player.networkHandler.sendPacket(new ScoreboardDisplayS2CPacket(ScoreboardDisplaySlot.SIDEBAR, null));
        PlayerNameColors.refresh(player);
        player.sendMessage(Text.literal(RankBoardLanguage.text(player, "scoreboard.disabled_by_op")).formatted(Formatting.GRAY), false);
    }
    private static String objectiveName(RankBoardMod.Period period, RankBoardMod.Metric metric, boolean personal) {
        String prefix = personal ? "rbp_" : "rbg_";
        return prefix + period.command.charAt(0) + "_" + metric.command.substring(0, Math.min(7, metric.command.length()));
    }
    private static boolean isRankBoardObjective(ScoreboardObjective objective) {
        String name = objective.getName();
        return name.startsWith("rbp_") || name.startsWith("rbg_") || name.startsWith("rbo_");
    }
    static RankBoardMod.Metric selectedMetric(UUID uuid) {
        Selection selection = SELECTIONS.get(uuid);
        return selection == null ? null : selection.metric;
    }
    private static void scheduleCarousel(UUID uuid) { NEXT_CAROUSEL_AT.put(uuid, carouselDeadline()); }
    private static long carouselDeadline() {
        return System.currentTimeMillis() + RankBoardConfig.get().carouselIntervalSeconds * 1000L;
    }
    private static RankBoardMod.Metric nextMetric(LeaderboardState state, RankBoardMod.Metric current) {
        RankBoardMod.Metric[] metrics = RankBoardMod.Metric.values();
        for (int offset = 1; offset <= metrics.length; offset++) {
            RankBoardMod.Metric candidate = metrics[(current.ordinal() + offset) % metrics.length];
            if (state.isMetricDisplayEnabled(candidate)) return candidate;
        }
        return current;
    }
    private static RankBoardMod.Metric firstEnabledMetric(LeaderboardState state) {
        for (RankBoardMod.Metric metric : RankBoardMod.Metric.values()) {
            if (state.isMetricDisplayEnabled(metric)) return metric;
        }
        return null;
    }
    private record Selection(RankBoardMod.Period period, RankBoardMod.Metric metric) { }

    private record ActivityKey(UUID uuid, RankBoardMod.Metric metric) { }

    private static final class ActivityRate {
        private final ArrayDeque<Long> changes = new ArrayDeque<>();
        private long lastSentAt;

        boolean shouldSend(long now, long windowMillis, int threshold, long throttleMillis) {
            while (!changes.isEmpty() && now - changes.peekFirst() >= windowMillis) changes.removeFirst();
            while (changes.size() > threshold) changes.removeFirst();
            changes.addLast(now);
            if (changes.size() <= threshold) {
                lastSentAt = now;
                return true;
            }
            if (now - lastSentAt >= throttleMillis) {
                lastSentAt = now;
                return true;
            }
            return false;
        }
    }
}
