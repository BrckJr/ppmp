package io.github.brckjr.ppmp.domain.model.performance;

import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.common.enums.ReferenceIndex;
import io.github.brckjr.ppmp.common.enums.TimeRange;

import java.math.BigDecimal;
import java.util.List;

/** Performance in the selected range; drawdowns and volatility in percent. */
public record PerformanceMetrics(
    ReferenceIndex benchmark,
    TimeRange timeRange,
    Currency currency,
    List<PerformancePoint> equityCurve,
    List<DrawdownPoint> drawdownSeries,
    List<RollingVolPoint> rollingVol,
    BigDecimal portfolioReturnPct,
    BigDecimal benchmarkReturnPct,
    boolean benchmarkAvailable,
    List<String> warnings
) {
}
