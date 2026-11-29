package cn.bamgdam.rankboard.mixin;

import cn.bamgdam.rankboard.LiveStatIndex;
import cn.bamgdam.rankboard.StatTotalsAccess;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import net.minecraft.stats.StatsCounter;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(StatsCounter.class)
public abstract class StatHandlerMixin implements StatTotalsAccess {
    static {
        LiveStatIndex.markMixinLoaded();
    }

    @Shadow
    @Final
    protected Object2IntMap<Stat<?>> stats;

    @Unique
    private long[] rankboard$totals;

    @Unique
    private int rankboard$generation;

    @Inject(method = "setValue", at = @At("HEAD"))
    private void rankboard$onSetValue(Player player, Stat<?> stat, int value, CallbackInfo ci) {
        int previous = this.stats.getInt(stat);
        if (previous == value) return;
        long[] totals = this.rankboard$totals;
        if (totals != null && this.rankboard$generation == LiveStatIndex.generation()) {
            LiveStatIndex.applyDelta(totals, stat, (long) value - (long) previous);
        }
        if (player instanceof ServerPlayer) {
            LiveStatIndex.markDirty(stat);
        }
    }

    @Override
    public long rankboard$readMetric(int metricOrdinal) {
        int currentGeneration = LiveStatIndex.ensureReady();
        long[] totals = this.rankboard$totals;
        if (totals == null || this.rankboard$generation != currentGeneration) {
            totals = LiveStatIndex.computeTotals(this.stats);
            this.rankboard$totals = totals;
            this.rankboard$generation = currentGeneration;
        }
        return totals[metricOrdinal];
    }

    @Override
    public void rankboard$invalidateTotals() {
        this.rankboard$totals = null;
        this.rankboard$generation = 0;
    }
}
