package io.github.brckjr.ppmp.common.enums;

import java.util.Locale;
import java.util.Optional;

/**
 * Currencies supported for ledger amounts. The enum name is what gets stored; {@link #isoCode()} is the ISO 4217
 * code used by market data (prices, FX rates). {@code YEN} predates the ISO naming and is kept for stored data.
 */
public enum Currency {
  EUR("EUR"),
  USD("USD"),
  YEN("JPY"),
  GBP("GBP"),
  CHF("CHF");

  private final String isoCode;

  Currency(String isoCode) {
    this.isoCode = isoCode;
  }

  public String isoCode() {
    return isoCode;
  }

  /** Resolves an ISO 4217 code or an enum name (case-insensitive); empty if the currency is not supported. */
  public static Optional<Currency> fromCode(String code) {
    if (code == null || code.isBlank()) {
      return Optional.empty();
    }
    String normalized = code.trim().toUpperCase(Locale.ROOT);
    for (Currency currency : values()) {
      if (currency.isoCode.equals(normalized) || currency.name().equals(normalized)) {
        return Optional.of(currency);
      }
    }
    return Optional.empty();
  }
}
