package cn.bamgdam.rankboard;

/** Mixin duck interface exposing incrementally maintained per-player metric totals. */
public interface StatTotalsAccess {
    long rankboard$readMetric(int metricOrdinal);

    void rankboard$invalidateTotals();
}
