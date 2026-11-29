package cn.bamgdam.rankboard;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import net.minecraft.stats.StatType;
import net.minecraft.stats.Stats;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Resolves custom statistics across ResourceLocation and Identifier generations without reflection. */
final class StatCompat {
    private static final Map<String, Stat<?>> CUSTOM_STATS = indexCustomStats();

    private StatCompat() {}

    static long custom(ServerPlayer player, String statName) {
        return player.getStats().getValue(customStat(statName));
    }

    static Stat<?> customStat(String statName) {
        Stat<?> stat = CUSTOM_STATS.get(statName);
        if (stat == null) throw new IllegalStateException("Could not find custom statistic " + statName);
        return stat;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Map<String, Stat<?>> indexCustomStats() {
        Map<String, Stat<?>> stats = new HashMap<>();
        StatType customType = Stats.CUSTOM;
        for (Object key : BuiltInRegistries.CUSTOM_STAT) {
            String id = key.toString();
            int separator = id.indexOf(':');
            String path = separator >= 0 ? id.substring(separator + 1) : id;
            stats.put(path.toUpperCase(Locale.ROOT), customType.get(key));
        }
        return Map.copyOf(stats);
    }
}
