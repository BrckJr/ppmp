package io.github.brckjr.ppmp.api.risk.dto;

import io.github.brckjr.ppmp.common.annotation.Required;
import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.common.enums.ReferenceIndex;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

@Schema(description = "Risk figures from the daily returns of the last year; null when there is not enough history")
public record RiskMetricsDto(
    @Schema(description = "Annualized volatility in percent") BigDecimal portfolioVolatilityPct,
    BigDecimal sharpeRatio,
    @Schema(description = "Largest peak-to-trough decline over the whole history, in percent (<= 0)") BigDecimal maxDrawdownPct,
    @Schema(description = "Sensitivity to the benchmark; null without enough benchmark prices") BigDecimal beta,
    @Schema(description = "Historical one-day Value-at-Risk at 95 %, positive loss in percent") BigDecimal valueAtRisk95Pct,
    @Required String riskScoreLabel,
    @Schema(description = "One-day VaR applied to the current value, in the base currency") BigDecimal valueAtRisk95Amount,
    @Required Currency currency,
    @Required ReferenceIndex benchmark,
    @Required String benchmarkName,
    @Required BigDecimal riskFreeRatePct,
    @Required Integer observations,
    @Required Boolean sufficientData,
    @Required List<String> warnings
) {
}
