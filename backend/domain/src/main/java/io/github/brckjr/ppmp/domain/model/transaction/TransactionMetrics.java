package io.github.brckjr.ppmp.domain.model.transaction;

import io.github.brckjr.ppmp.common.enums.Currency;

import java.math.BigDecimal;

/**
 * Aggregates of the transactions in a period, converted into {@code currency} (the user's base currency) at the FX
 * rate of each transaction's day. {@code complete} is false if some transactions could not be converted for lack of
 * FX rates; those are left out of the sums.
 */
public record TransactionMetrics(
  BigDecimal totalDividends,
  BigDecimal netCapitalInflow,
  BigDecimal totalVolume,
  BigDecimal totalFees,
  BigDecimal totalTaxes,
  Currency currency,
  boolean complete
) {

}
