package io.github.brckjr.ppmp.domain.model.valuation;

import io.github.brckjr.ppmp.common.enums.Currency;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

/**
 * Daily valuation history of a user's portfolio in the base currency.
 *
 * <p>Buys that exceed the available cash in their currency are treated as funded by an implicit deposit (the
 * shortfall counts as external inflow), so portfolios recorded without deposits still get a sensible value and
 * return. Amounts in currencies without any FX rate into the base currency are left out and listed in
 * {@code missingFxCurrencies}.
 */
public record PortfolioValuation(
    Currency baseCurrency,
    List<ValuationPoint> points,
    List<ValuedPosition> positions,
    Set<Currency> missingFxCurrencies
) {

  public static PortfolioValuation empty(Currency baseCurrency) {
    return new PortfolioValuation(baseCurrency, List.of(), List.of(), Set.of());
  }

  public boolean isEmpty() {
    return points.isEmpty();
  }

  public ValuationPoint latest() {
    return points.getLast();
  }

  public BigDecimal currentValue() {
    return isEmpty() ? BigDecimal.ZERO : latest().value();
  }

  public boolean complete() {
    return missingFxCurrencies.isEmpty();
  }

  /** Human-readable data-quality hints for the UI. */
  public List<String> warnings() {
    List<String> warnings = new java.util.ArrayList<>();
    if (!missingFxCurrencies.isEmpty()) {
      warnings.add("No FX rate into " + baseCurrency.isoCode() + " for " + missingFxCurrencies.stream().map(Currency::isoCode).sorted().toList()
        + "; these amounts are left out.");
    }
    List<String> estimated = positions.stream().filter(ValuedPosition::priceFromTrade)
      .map(position -> position.instrument().getTicker().orElse(position.instrument().getId().toString())).sorted().toList();
    if (!estimated.isEmpty()) {
      warnings.add("No market prices for " + estimated + "; valued at the last trade price.");
    }
    return List.copyOf(warnings);
  }

  public double[] dailyReturns() {
    // The first point has no predecessor and therefore no return
    return points.stream().skip(1).mapToDouble(ValuationPoint::dailyReturn).toArray();
  }
}
