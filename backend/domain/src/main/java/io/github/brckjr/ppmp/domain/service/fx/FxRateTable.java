package io.github.brckjr.ppmp.domain.service.fx;

import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.domain.model.fx.FxRate;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * In-memory lookup of FX rates. A rate for a day is the latest rate on or before that day; if there is none (the day
 * lies before the first stored rate) the earliest stored rate is used. Pairs are resolved directly, inversely, or as
 * a cross rate via one intermediate currency (e.g. USD → EUR → CHF).
 */
public final class FxRateTable {

  static final MathContext MATH_CONTEXT = new MathContext(34, RoundingMode.HALF_EVEN);

  private final Map<Currency, Map<Currency, TreeMap<LocalDate, BigDecimal>>> rates = new EnumMap<>(Currency.class);

  public FxRateTable(Collection<FxRate> fxRates) {
    for (FxRate rate : fxRates) {
      rates.computeIfAbsent(rate.getBaseCurrency(), ignored -> new EnumMap<>(Currency.class))
        .computeIfAbsent(rate.getQuoteCurrency(), ignored -> new TreeMap<>())
        .put(rate.getRateDate(), rate.getRate());
    }
  }

  public static FxRateTable empty() {
    return new FxRateTable(java.util.List.of());
  }

  /** Units of {@code to} for one unit of {@code from} on the given day. */
  public Optional<BigDecimal> rate(Currency from, Currency to, LocalDate date) {
    if (from == to) {
      return Optional.of(BigDecimal.ONE);
    }
    Optional<BigDecimal> direct = directOrInverse(from, to, date);
    if (direct.isPresent()) {
      return direct;
    }
    for (Currency pivot : Currency.values()) {
      if (pivot == from || pivot == to) {
        continue;
      }
      Optional<BigDecimal> first = directOrInverse(from, pivot, date);
      Optional<BigDecimal> second = first.isPresent() ? directOrInverse(pivot, to, date) : Optional.empty();
      if (second.isPresent()) {
        return Optional.of(first.get().multiply(second.get(), MATH_CONTEXT));
      }
    }
    return Optional.empty();
  }

  public Optional<BigDecimal> convert(BigDecimal amount, Currency from, Currency to, LocalDate date) {
    if (amount == null) {
      return Optional.empty();
    }
    return rate(from, to, date).map(rate -> amount.multiply(rate, MATH_CONTEXT));
  }

  private Optional<BigDecimal> directOrInverse(Currency from, Currency to, LocalDate date) {
    Optional<BigDecimal> direct = lookup(from, to, date);
    if (direct.isPresent()) {
      return direct;
    }
    return lookup(to, from, date).map(inverse -> BigDecimal.ONE.divide(inverse, MATH_CONTEXT));
  }

  private Optional<BigDecimal> lookup(Currency base, Currency quote, LocalDate date) {
    TreeMap<LocalDate, BigDecimal> series = rates.getOrDefault(base, Map.of()).get(quote);
    if (series == null || series.isEmpty()) {
      return Optional.empty();
    }
    Map.Entry<LocalDate, BigDecimal> entry = series.floorEntry(date);
    return Optional.of(entry != null ? entry.getValue() : series.firstEntry().getValue());
  }
}
