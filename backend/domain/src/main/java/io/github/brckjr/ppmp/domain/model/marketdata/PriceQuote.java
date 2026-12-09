package io.github.brckjr.ppmp.domain.model.marketdata;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * One daily price of an instrument as delivered by an import or a market data provider, in the instrument's
 * currency. Only the close is mandatory: missing open/high/low fall back to the close, a missing volume to 0.
 */
public record PriceQuote(
    LocalDate date,
    BigDecimal open,
    BigDecimal high,
    BigDecimal low,
    BigDecimal close,
    BigDecimal adjClose,
    Long volume
) {

  public PriceQuote {
    Objects.requireNonNull(date, "Price date cannot be null");
    Objects.requireNonNull(close, "Close price cannot be null");
    open = open == null ? close : open;
    high = high == null ? close.max(open) : high;
    low = low == null ? close.min(open) : low;
    volume = volume == null ? 0L : volume;
    requirePositive("close", close);
    requirePositive("open", open);
    requirePositive("high", high);
    requirePositive("low", low);
    if (adjClose != null) {
      requirePositive("adjusted close", adjClose);
    }
    if (high.compareTo(low) < 0) {
      throw new IllegalArgumentException("High must not be below low on " + date);
    }
    if (volume < 0) {
      throw new IllegalArgumentException("Volume must not be negative on " + date);
    }
  }

  public static PriceQuote ofClose(LocalDate date, BigDecimal close) {
    return new PriceQuote(date, null, null, null, close, null, null);
  }

  private static void requirePositive(String field, BigDecimal value) {
    if (value.signum() <= 0) {
      throw new IllegalArgumentException("Price " + field + " must be positive");
    }
  }
}
