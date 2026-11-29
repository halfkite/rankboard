package cn.bamgdam.rankboard;

import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityPose;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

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

    static void join(MinecraftServer value, ServerPlayerEntity player) {
        if (server != value) start(value);
        if (player.getStatHandler() instanceof StatTotalsAccess access) {
            access.rankboard$invalidateTotals();
        }
        PLAYER_STATES.put(player.getUuid(), new PlayerState(player, tick));
        LeaderboardState.get(value).ensureCustomMetric(player.getUuid(), RankBoardMod.Metric.ELYTRA_DISTANCE,
                RankBoardMod.Metric.ELYTRA_DISTANCE.read(player));
    }

    static void disconnect(MinecraftServer value, ServerPlayerEntity player) {
        if (server != value) return;
        PlayerState state = PLAYER_STATES.remove(player.getUuid());
        if (state != null) {
            process(player, state, tick);
            processFlight(player, state);
        }
        flush(value);
    }

    static void tick(MinecraftServer value) {
        if (server != value) start(value);
        tick++;
        for (ServerPlayerEntity player : value.getPlayerManager().getPlayerList()) {
            PlayerState state = PLAYER_STATES.get(player.getUuid());
            if (state == null) {
                state = new PlayerState(player, tick);
                PLAYER_STATES.put(player.getUuid(), state);
            }
            process(player, state, tick);
            processFlight(player, state);
        }
        if (RankBoardConfig.get().bedrockBreakLeaderboardEnabled && tick % 20L == 0L) scanBedrock(value);
        else if (!RankBoardConfig.get().bedrockBreakLeaderboardEnabled && !BEDROCK_WATCHERS.isEmpty()) BEDROCK_WATCHERS.clear();
        if (tick % 20L == 0L) flush(value);
    }

    private static void processFlight(ServerPlayerEntity player, PlayerState state) {
        boolean flying = player.getPose() == EntityPose.GLIDING;
        if (!flying && !state.fallFlying) return;
        Object world = PlayerCompat.world(player);
        if (state.fallFlying) {
            long centimeters = FlightDistanceMath.deltaCentimeters(true, flying,
                    state.flightWorld == world,
                    player.getX() - state.flightX, player.getY() - state.flightY, player.getZ() - state.flightZ);
            if (centimeters > 0) addPending(PENDING_ELYTRA, player.getUuid(), centimeters);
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

    private static void process(ServerPlayerEntity player, PlayerState state, long now) {
        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        boolean moved = x != state.x || y != state.y || z != state.z;
        if (moved) {
            if (state.afk) addPending(PENDING_AFK, player.getUuid(), Math.max(0L, now - state.countedTick));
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
            addPending(PENDING_AFK, player.getUuid(), Math.max(0L, now - state.countedTick));
            state.countedTick = now;
        }
    }

    private static void scanBedrock(MinecraftServer value) {
        Map<BlockPos, UUID> seenThisPass = new HashMap<>();
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (ServerPlayerEntity player : value.getPlayerManager().getPlayerList()) {
            World world = PlayerCompat.world(player);
            BlockPos center = player.getBlockPos();
            int cx = center.getX();
            int cy = center.getY();
            int cz = center.getZ();
            for (int dx = -5; dx <= 5; dx++) for (int dy = -5; dy <= 5; dy++) for (int dz = -5; dz <= 5; dz++) {
                if (dx * dx + dy * dy + dz * dz > 25) continue;
                mutable.set(cx + dx, cy + dy, cz + dz);
                if (world.getBlockState(mutable).isOf(Blocks.BEDROCK)) {
                    BlockPos pos = mutable.toImmutable();
                    UUID previous = seenThisPass.get(pos);
                    if (previous == null || distanceSquared(value, previous, pos) > distanceSquared(player, pos)) {
                        seenThisPass.put(pos, player.getUuid());
                    }
                }
            }
        }
        // A watched bedrock block which is no longer bedrock was removed while it was near a player.
        if (!BEDROCK_WATCHERS.isEmpty()) {
            BEDROCK_WATCHERS.entrySet().removeIf(entry -> {
                BlockPos pos = entry.getKey();
                if (seenThisPass.containsKey(pos)) return false;
                ServerPlayerEntity watcher = value.getPlayerManager().getPlayer(entry.getValue());
                if (watcher != null && !PlayerCompat.world(watcher).getBlockState(pos).isOf(Blocks.BEDROCK)
                        && distanceSquared(watcher, pos) <= 36.0) {
                    addPending(PENDING_BEDROCK, watcher.getUuid(), 1L);
                }
                return true;
            });
        }
        BEDROCK_WATCHERS.putAll(seenThisPass);
    }

    private static double distanceSquared(MinecraftServer value, UUID uuid, BlockPos pos) {
        ServerPlayerEntity player = value.getPlayerManager().getPlayer(uuid);
        return player == null ? Double.MAX_VALUE : distanceSquared(player, pos);
    }

    private static double distanceSquared(ServerPlayerEntity player, BlockPos pos) {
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

        PlayerState(ServerPlayerEntity player, long now) {
            this.x = player.getX();
            this.y = player.getY();
            this.z = player.getZ();
            this.lastMovementTick = now;
            this.countedTick = now;
            if (player.getPose() == EntityPose.GLIDING) {
                this.flightX = this.x;
                this.flightY = this.y;
                this.flightZ = this.z;
                this.flightWorld = PlayerCompat.world(player);
                this.fallFlying = true;
            }
        }
    }
}
