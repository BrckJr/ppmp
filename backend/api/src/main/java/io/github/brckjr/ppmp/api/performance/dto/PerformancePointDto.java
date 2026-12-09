package io.github.brckjr.ppmp.api.performance.dto;

import io.github.brckjr.ppmp.common.annotation.Required;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PerformancePointDto(
    @Required LocalDate date,
    @Schema(description = "Portfolio value in the base currency") @Required BigDecimal value,
    @Schema(description = "Time-weighted return since the start of the range, in percent") @Required BigDecimal portfolioReturnPct,
    @Schema(description = "Benchmark return since the start of the range, in percent; absent without benchmark prices") BigDecimal benchmarkReturnPct
) {
}
