package cn.bamgdam.rankboard;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import net.minecraft.stats.Stats;
import net.minecraft.stats.StatsCounter;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Maintains O(1) stat-to-metric bitmask mappings and event-driven dirty metric tracking.
 * Eliminates per-tick full-registry stat iteration across all aggregate leaderboards.
 */
public final class LiveStatIndex {
    private static final int METRIC_COUNT = RankBoardMod.Metric.values().length;
    private static final AtomicInteger DIRTY_METRICS = new AtomicInteger();
    private static volatile Reference2IntOpenHashMap<Stat<?>> statMasks = new Reference2IntOpenHashMap<>();
    private static volatile int generation;
    private static volatile boolean mixinLoaded;

    private static volatile Stat<?>[] foodStats = new Stat<?>[0];
    private static volatile Stat<?>[] minedStats = new Stat<?>[0];
    private static volatile Stat<?>[] placedStats = new Stat<?>[0];
    private static volatile Stat<?>[] droppedStats = new Stat<?>[0];
    private static volatile Stat<?>[] pickedUpStats = new Stat<?>[0];
    private static volatile Stat<?>[] craftedStats = new Stat<?>[0];
    private static volatile Stat<?>[] redstoneStats = new Stat<?>[0];

    static {
        statMasks.defaultReturnValue(0);
    }

    private LiveStatIndex() { }

    public static void markMixinLoaded() { mixinLoaded = true; }

    public static int generation() { return generation; }

    public static int ensureReady() {
        int current = generation;
        if (current != 0) return current;
        StatReader.ensureItemSetsReady();
        return generation;
    }

    static boolean isTracking(MinecraftServer server) {
        if (mixinLoaded) return true;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            return player.getStats() instanceof StatTotalsAccess;
        }
        return false;
    }

    static synchronized void rebuild(List<Block> blocks, List<Item> items,
                                     List<Item> foodItems, List<Item> blockItems, List<Item> redstoneItems) {
        Reference2IntOpenHashMap<Stat<?>> masks = new Reference2IntOpenHashMap<>(
                blocks.size() + items.size() * 4 + 32);
        masks.defaultReturnValue(0);

        Stat<?>[] mined = new Stat<?>[blocks.size()];
        int minedBit = bit(RankBoardMod.Metric.MINED);
        for (int i = 0; i < blocks.size(); i++) {
            Stat<?> stat = Stats.BLOCK_MINED.get(blocks.get(i));
            mined[i] = stat;
            addMask(masks, stat, minedBit);
        }

        Stat<?>[] dropped = new Stat<?>[items.size()];
        Stat<?>[] pickedUp = new Stat<?>[items.size()];
        Stat<?>[] crafted = new Stat<?>[items.size()];
        int droppedBit = bit(RankBoardMod.Metric.DROPPED);
        int pickedUpBit = bit(RankBoardMod.Metric.PICKED_UP);
        int craftedBit = bit(RankBoardMod.Metric.CRAFTED);
        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            Stat<?> dropStat = Stats.ITEM_DROPPED.get(item);
            Stat<?> pickStat = Stats.ITEM_PICKED_UP.get(item);
            Stat<?> craftStat = Stats.ITEM_CRAFTED.get(item);
            dropped[i] = dropStat;
            pickedUp[i] = pickStat;
            crafted[i] = craftStat;
            addMask(masks, dropStat, droppedBit);
            addMask(masks, pickStat, pickedUpBit);
            addMask(masks, craftStat, craftedBit);
        }

        Stat<?>[] food = new Stat<?>[foodItems.size()];
        int foodBit = bit(RankBoardMod.Metric.FOOD);
        for (int i = 0; i < foodItems.size(); i++) {
            Stat<?> stat = Stats.ITEM_USED.get(foodItems.get(i));
            food[i] = stat;
            addMask(masks, stat, foodBit);
        }

        Stat<?>[] placed = new Stat<?>[blockItems.size()];
        int placedBit = bit(RankBoardMod.Metric.PLACED);
        for (int i = 0; i < blockItems.size(); i++) {
            Stat<?> stat = Stats.ITEM_USED.get(blockItems.get(i));
            placed[i] = stat;
            addMask(masks, stat, placedBit);
        }

        Stat<?>[] redstone = new Stat<?>[redstoneItems.size()];
        int redstoneBit = bit(RankBoardMod.Metric.REDSTONE_PLACED);
        for (int i = 0; i < redstoneItems.size(); i++) {
            Stat<?> stat = Stats.ITEM_USED.get(redstoneItems.get(i));
            redstone[i] = stat;
            addMask(masks, stat, redstoneBit);
        }

        addMask(masks, StatCompat.customStat("PLAY_TIME"), bit(RankBoardMod.Metric.PLAY_TIME));
        addMask(masks, StatCompat.customStat("DEATHS"), bit(RankBoardMod.Metric.DEATHS));
        addMask(masks, StatCompat.customStat("AVIATE_ONE_CM"), bit(RankBoardMod.Metric.ELYTRA_DISTANCE));
        addMask(masks, StatCompat.customStat("JUMP"), bit(RankBoardMod.Metric.JUMPS));
        addMask(masks, StatCompat.customStat("MOB_KILLS"), bit(RankBoardMod.Metric.KILLS));
        addMask(masks, StatCompat.customStat("PLAYER_KILLS"),
                bit(RankBoardMod.Metric.KILLS) | bit(RankBoardMod.Metric.PVP_KILLS));
        addMask(masks, StatCompat.customStat("ANIMALS_BRED"), bit(RankBoardMod.Metric.BREEDING));
        addMask(masks, StatCompat.customStat("TRADED_WITH_VILLAGER"), bit(RankBoardMod.Metric.TRADES));
        addMask(masks, StatCompat.customStat("FISH_CAUGHT"), bit(RankBoardMod.Metric.FISHING));
        addMask(masks, StatCompat.customStat("DAMAGE_TAKEN"), bit(RankBoardMod.Metric.DAMAGE_TAKEN));
        addMask(masks, StatCompat.customStat("DAMAGE_DEALT"), bit(RankBoardMod.Metric.DAMAGE_DEALT));

        minedStats = mined;
        droppedStats = dropped;
        pickedUpStats = pickedUp;
        craftedStats = crafted;
        foodStats = food;
        placedStats = placed;
        redstoneStats = redstone;
        statMasks = masks;

        int nextGen = generation + 1;
        generation = nextGen == 0 ? 1 : nextGen;
        DIRTY_METRICS.set(0);
    }

    public static long[] computeTotals(Object2IntMap<Stat<?>> statMap) {
        ensureReady();
        long[] totals = new long[METRIC_COUNT];
        Reference2IntOpenHashMap<Stat<?>> masks = statMasks;
        synchronized (statMap) {
            for (Object2IntMap.Entry<Stat<?>> entry : statMap.object2IntEntrySet()) {
                int value = entry.getIntValue();
                if (value == 0) continue;
                int mask = masks.getInt(entry.getKey());
                while (mask != 0) {
                    int bitIndex = Integer.numberOfTrailingZeros(mask);
                    totals[bitIndex] += value;
                    mask &= mask - 1;
                }
            }
        }
        return totals;
    }

    public static void applyDelta(long[] totals, Stat<?> stat, long delta) {
        int mask = statMasks.getInt(stat);
        while (mask != 0) {
            int bitIndex = Integer.numberOfTrailingZeros(mask);
            totals[bitIndex] += delta;
            mask &= mask - 1;
        }
    }

    public static void markDirty(Stat<?> stat) {
        int mask = statMasks.getInt(stat);
        if (mask != 0) DIRTY_METRICS.getAndUpdate(current -> current | mask);
    }

    static void markMetricDirty(RankBoardMod.Metric metric) {
        int mask = bit(metric);
        DIRTY_METRICS.getAndUpdate(current -> current | mask);
    }

    static int consumeDirtyMetrics() { return DIRTY_METRICS.getAndSet(0); }

    static void clearDirtyMetrics() { DIRTY_METRICS.set(0); }

    static long read(ServerPlayer player, RankBoardMod.Metric metric) {
        StatsCounter handler = player.getStats();
        if (handler instanceof StatTotalsAccess access) {
            return access.rankboard$readMetric(metric.ordinal());
        }
        ensureReady();
        return switch (metric) {
            case FOOD -> sumStats(handler, foodStats);
            case MINED -> sumStats(handler, minedStats);
            case PLACED -> sumStats(handler, placedStats);
            case DROPPED -> sumStats(handler, droppedStats);
            case PICKED_UP -> sumStats(handler, pickedUpStats);
            case CRAFTED -> sumStats(handler, craftedStats);
            case REDSTONE_PLACED -> sumStats(handler, redstoneStats);
            default -> metric.read(player);
        };
    }

    private static long sumStats(StatsCounter handler, Stat<?>[] stats) {
        long sum = 0L;
        for (Stat<?> stat : stats) sum += handler.getValue(stat);
        return sum;
    }

    private static void addMask(Reference2IntOpenHashMap<Stat<?>> masks, Stat<?> stat, int bitMask) {
        masks.put(stat, masks.getInt(stat) | bitMask);
    }

    private static int bit(RankBoardMod.Metric metric) { return 1 << metric.ordinal(); }
}
