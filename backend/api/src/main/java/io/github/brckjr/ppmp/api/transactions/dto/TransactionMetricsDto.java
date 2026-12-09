package io.github.brckjr.ppmp.api.transactions.dto;

import io.github.brckjr.ppmp.common.annotation.Required;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

import java.math.BigDecimal;

public record TransactionMetricsDto(
  @Required BigDecimal totalDividends,
  @Required BigDecimal netCapitalInflow,
  @Required BigDecimal totalVolume,
  @Required BigDecimal totalFees,
  @Required BigDecimal totalTaxes,
  @Required String currency,
  @Schema(description = "false if some transactions could not be converted into the base currency for lack of FX rates")
  @Required Boolean complete
) {
}
