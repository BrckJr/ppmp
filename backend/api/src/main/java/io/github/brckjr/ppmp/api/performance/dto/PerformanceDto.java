package io.github.brckjr.ppmp.api.performance.dto;

import io.github.brckjr.ppmp.common.annotation.Required;
import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.common.enums.ReferenceIndex;
import io.github.brckjr.ppmp.common.enums.TimeRange;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

public record PerformanceDto(
    @Required ReferenceIndex benchmark,
    @Required String benchmarkName,
    @Required TimeRange timeRange,
    @Required Currency currency,
    @Required List<PerformancePointDto> equityCurve,
    @Schema(description = "Decline from the running peak within the range, in percent (<= 0)") @Required List<DrawdownPointDto> drawdownSeries,
    @Schema(description = "Six-month annualized volatility, in percent") @Required List<RollingVolPointDto> rollingVol,
    BigDecimal portfolioReturnPct,
    BigDecimal benchmarkReturnPct,
    @Required Boolean benchmarkAvailable,
    @Schema(description = "Data-quality hints, e.g. missing FX rates or benchmark prices") @Required List<String> warnings
) {
}
