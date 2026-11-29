package cn.bamgdam.rankboard;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Tracks runtime metrics, including counters that exceed vanilla's bounded statistics. */
final class RuntimeMetricTracker {
    private static final long AFK_THRESHOLD_TICKS = 3L * 60L * 20L;
    private static final Map<UUID, PlayerState> PLAYER_STATES = new HashMap<>();
    private static final Map<UUID, Long> PENDING_AFK = new HashMap<>();
    private static final Map<UUID, Long> PENDING_BEDROCK = new HashMap<>();
    private static final Map<UUID, Long> PENDING_ELYTRA = new HashMap<>();
    private static final Map<BlockPos, UUID> BEDROCK_WATCHERS = new HashMap<>();
    private static MinecraftServer server;
    private static long tick;

    private RuntimeMetricTracker() { }

    static void start(MinecraftServer value) {
        server = value;
        tick = 0;
        PLAYER_STATES.clear();
        PENDING_AFK.clear();
        PENDING_BEDROCK.clear();
        PENDING_ELYTRA.clear();
        BEDROCK_WATCHERS.clear();
    }

    static void stop(MinecraftServer value) {
        if (server != value) return;
        flush(value);
        PLAYER_STATES.clear();
        PENDING_AFK.clear();
        PENDING_BEDROCK.clear();
        PENDING_ELYTRA.clear();
        BEDROCK_WATCHERS.clear();
        server = null;
    }

    static void join(MinecraftServer value, ServerPlayer player) {
        if (server != value) start(value);
        if (player.getStats() instanceof StatTotalsAccess access) {
            access.rankboard$invalidateTotals();
        }
        PLAYER_STATES.put(player.getUUID(), new PlayerState(player, tick));
        LeaderboardState.get(value).ensureCustomMetric(player.getUUID(), RankBoardMod.Metric.ELYTRA_DISTANCE,
                RankBoardMod.Metric.ELYTRA_DISTANCE.read(player));
    }

    static void disconnect(MinecraftServer value, ServerPlayer player) {
        if (server != value) return;
        PlayerState state = PLAYER_STATES.remove(player.getUUID());
        if (state != null) {
            process(player, state, tick);
            processFlight(player, state);
        }
        flush(value);
    }

    static void tick(MinecraftServer value) {
        if (server != value) start(value);
        tick++;
        for (ServerPlayer player : value.getPlayerList().getPlayers()) {
            PlayerState state = PLAYER_STATES.get(player.getUUID());
            if (state == null) {
                state = new PlayerState(player, tick);
                PLAYER_STATES.put(player.getUUID(), state);
            }
            process(player, state, tick);
            processFlight(player, state);
        }
        if (RankBoardConfig.get().bedrockBreakLeaderboardEnabled && tick % 20L == 0L) scanBedrock(value);
        else if (!RankBoardConfig.get().bedrockBreakLeaderboardEnabled && !BEDROCK_WATCHERS.isEmpty()) BEDROCK_WATCHERS.clear();
        if (tick % 20L == 0L) flush(value);
    }

    private static void processFlight(ServerPlayer player, PlayerState state) {
        boolean flying = player.getPose() == Pose.FALL_FLYING;
        if (!flying && !state.fallFlying) return;
        Object world = player.level();
        if (state.fallFlying) {
            long centimeters = FlightDistanceMath.deltaCentimeters(true, flying,
                    state.flightWorld == world,
                    player.getX() - state.flightX, player.getY() - state.flightY, player.getZ() - state.flightZ);
            if (centimeters > 0) addPending(PENDING_ELYTRA, player.getUUID(), centimeters);
        }
        if (flying) {
            state.flightX = player.getX();
            state.flightY = player.getY();
            state.flightZ = player.getZ();
            state.flightWorld = world;
            state.fallFlying = true;
        } else {
            state.flightWorld = null;
            state.fallFlying = false;
        }
    }

    private static void process(ServerPlayer player, PlayerState state, long now) {
        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        boolean moved = x != state.x || y != state.y || z != state.z;
        if (moved) {
            if (state.afk) addPending(PENDING_AFK, player.getUUID(), Math.max(0L, now - state.countedTick));
            state.afk = false;
            state.lastMovementTick = now;
            state.countedTick = now;
            state.x = x;
            state.y = y;
            state.z = z;
            return;
        }
        if (now - state.lastMovementTick >= AFK_THRESHOLD_TICKS) {
            if (!state.afk) {
                state.afk = true;
                // Count the complete three-minute threshold, not only time after it.
                state.countedTick = state.lastMovementTick;
            }
            addPending(PENDING_AFK, player.getUUID(), Math.max(0L, now - state.countedTick));
            state.countedTick = now;
        }
    }

    private static void scanBedrock(MinecraftServer value) {
        Map<BlockPos, UUID> seenThisPass = new HashMap<>();
        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos();
        for (ServerPlayer player : value.getPlayerList().getPlayers()) {
            Level world = player.level();
            BlockPos center = player.blockPosition();
            int cx = center.getX();
            int cy = center.getY();
            int cz = center.getZ();
            for (int dx = -5; dx <= 5; dx++) for (int dy = -5; dy <= 5; dy++) for (int dz = -5; dz <= 5; dz++) {
                if (dx * dx + dy * dy + dz * dz > 25) continue;
                mutable.set(cx + dx, cy + dy, cz + dz);
                if (world.getBlockState(mutable).is(Blocks.BEDROCK)) {
                    BlockPos pos = mutable.immutable();
                    UUID previous = seenThisPass.get(pos);
                    if (previous == null || distanceSquared(value, previous, pos) > distanceSquared(player, pos)) {
                        seenThisPass.put(pos, player.getUUID());
                    }
                }
            }
        }
        // A watched bedrock block which is no longer bedrock was removed while it was near a player.
        if (!BEDROCK_WATCHERS.isEmpty()) {
            BEDROCK_WATCHERS.entrySet().removeIf(entry -> {
                BlockPos pos = entry.getKey();
                if (seenThisPass.containsKey(pos)) return false;
                ServerPlayer watcher = value.getPlayerList().getPlayer(entry.getValue());
                if (watcher != null && !watcher.level().getBlockState(pos).is(Blocks.BEDROCK)
                        && distanceSquared(watcher, pos) <= 36.0) {
                    addPending(PENDING_BEDROCK, watcher.getUUID(), 1L);
                }
                return true;
            });
        }
        BEDROCK_WATCHERS.putAll(seenThisPass);
    }

    private static double distanceSquared(MinecraftServer value, UUID uuid, BlockPos pos) {
        ServerPlayer player = value.getPlayerList().getPlayer(uuid);
        return player == null ? Double.MAX_VALUE : distanceSquared(player, pos);
    }

    private static double distanceSquared(ServerPlayer player, BlockPos pos) {
        double dx = player.getX() - (pos.getX() + 0.5);
        double dy = player.getY() - (pos.getY() + 0.5);
        double dz = player.getZ() - (pos.getZ() + 0.5);
        return dx * dx + dy * dy + dz * dz;
    }

    private static void addPending(Map<UUID, Long> pending, UUID uuid, long amount) {
        if (amount <= 0) return;
        pending.merge(uuid, amount, (oldValue, newValue) -> {
            try { return Math.addExact(oldValue, newValue); }
            catch (ArithmeticException ignored) { return Long.MAX_VALUE; }
        });
    }

    private static void flush(MinecraftServer value) {
        if (PENDING_AFK.isEmpty() && PENDING_BEDROCK.isEmpty() && PENDING_ELYTRA.isEmpty()) return;
        LeaderboardState state = LeaderboardState.get(value);
        if (!PENDING_AFK.isEmpty()) {
            PENDING_AFK.forEach((uuid, amount) -> state.addCustomMetric(uuid, RankBoardMod.Metric.AFK_TIME, amount));
            PENDING_AFK.clear();
            LiveStatIndex.markMetricDirty(RankBoardMod.Metric.AFK_TIME);
        }
        if (!PENDING_BEDROCK.isEmpty()) {
            PENDING_BEDROCK.forEach((uuid, amount) -> state.addCustomMetric(uuid, RankBoardMod.Metric.BEDROCK_BROKEN, amount));
            PENDING_BEDROCK.clear();
            LiveStatIndex.markMetricDirty(RankBoardMod.Metric.BEDROCK_BROKEN);
        }
        if (!PENDING_ELYTRA.isEmpty()) {
            PENDING_ELYTRA.forEach((uuid, amount) -> state.addCustomMetric(uuid, RankBoardMod.Metric.ELYTRA_DISTANCE, amount));
            PENDING_ELYTRA.clear();
            LiveStatIndex.markMetricDirty(RankBoardMod.Metric.ELYTRA_DISTANCE);
        }
    }

    private static final class PlayerState {
        double x;
        double y;
        double z;
        long lastMovementTick;
        long countedTick;
        boolean afk;
        double flightX;
        double flightY;
        double flightZ;
        Object flightWorld;
        boolean fallFlying;

        PlayerState(ServerPlayer player, long now) {
            this.x = player.getX();
            this.y = player.getY();
            this.z = player.getZ();
            this.lastMovementTick = now;
            this.countedTick = now;
            if (player.getPose() == Pose.FALL_FLYING) {
                this.flightX = this.x;
                this.flightY = this.y;
                this.flightZ = this.z;
                this.flightWorld = player.level();
                this.fallFlying = true;
            }
        }
    }
}
