package io.github.brckjr.ppmp.domain.model.performance;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * @param value              portfolio value in the base currency
 * @param portfolioReturnPct time-weighted return since the start of the range, in percent
 * @param benchmarkReturnPct benchmark return since the start of the range, in percent; null without benchmark data
 */
public record PerformancePoint(
    LocalDate date,
    BigDecimal value,
    BigDecimal portfolioReturnPct,
    BigDecimal benchmarkReturnPct
) {
}
