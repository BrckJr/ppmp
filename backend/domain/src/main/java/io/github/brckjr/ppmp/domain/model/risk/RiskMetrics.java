package io.github.brckjr.ppmp.domain.model.risk;

import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.common.enums.ReferenceIndex;

import java.math.BigDecimal;
import java.util.List;

/**
 * Risk figures from the daily returns of the last year. Ratios and percentages are null when there are fewer
 * observations than required ({@code sufficientData = false}); beta is also null without benchmark data.
 *
 * @param valueAtRisk95Pct    historical one-day VaR at 95 % as a positive loss in percent
 * @param valueAtRisk95Amount the same applied to the current portfolio value, in {@code currency}
 */
public record RiskMetrics(
    BigDecimal portfolioVolatilityPct,
    BigDecimal sharpeRatio,
    BigDecimal maxDrawdownPct,
    BigDecimal beta,
    BigDecimal valueAtRisk95Pct,
    String riskScoreLabel,
    BigDecimal valueAtRisk95Amount,
    Currency currency,
    ReferenceIndex benchmark,
    BigDecimal riskFreeRatePct,
    int observations,
    boolean sufficientData,
    List<String> warnings
) {
}
