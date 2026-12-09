package io.github.brckjr.ppmp.domain.model.fx;

import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.domain.model.BaseModel;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Daily exchange rate: 1 unit of {@code base} costs {@code rate} units of {@code quote}. Global master data. */
public class FxRate extends BaseModel {

  private final Currency baseCurrency;
  private final Currency quoteCurrency;
  private final LocalDate rateDate;
  private final BigDecimal rate;
  private final String source;

  private FxRate(Currency baseCurrency, Currency quoteCurrency, LocalDate rateDate, BigDecimal rate, String source) {
    super();
    this.baseCurrency = baseCurrency;
    this.quoteCurrency = quoteCurrency;
    this.rateDate = rateDate;
    this.rate = rate;
    this.source = source;
  }

  private FxRate(
      UUID id,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt,
      Currency baseCurrency,
      Currency quoteCurrency,
      LocalDate rateDate,
      BigDecimal rate,
      String source
  ) {
    super(id, createdAt, updatedAt);
    this.baseCurrency = baseCurrency;
    this.quoteCurrency = quoteCurrency;
    this.rateDate = rateDate;
    this.rate = rate;
    this.source = source;
  }

  public static FxRate create(Currency baseCurrency, Currency quoteCurrency, LocalDate rateDate, BigDecimal rate, String source) {
    Objects.requireNonNull(baseCurrency, "Base currency cannot be null");
    Objects.requireNonNull(quoteCurrency, "Quote currency cannot be null");
    Objects.requireNonNull(rateDate, "Rate date cannot be null");
    Objects.requireNonNull(rate, "Rate cannot be null");
    if (baseCurrency == quoteCurrency) {
      throw new IllegalArgumentException("Base and quote currency must differ");
    }
    if (rate.signum() <= 0) {
      throw new IllegalArgumentException("FX rate must be positive");
    }
    if (source != null && source.length() > 50) {
      throw new IllegalArgumentException("FX rate source cannot exceed 50 characters");
    }
    return new FxRate(baseCurrency, quoteCurrency, rateDate, rate, source);
  }

  public static FxRate reconstitute(
      UUID id,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt,
      Currency baseCurrency,
      Currency quoteCurrency,
      LocalDate rateDate,
      BigDecimal rate,
      String source
  ) {
    return new FxRate(id, createdAt, updatedAt, baseCurrency, quoteCurrency, rateDate, rate, source);
  }

  // --- Getters ---

  public Currency getBaseCurrency() {
    return baseCurrency;
  }

  public Currency getQuoteCurrency() {
    return quoteCurrency;
  }

  public LocalDate getRateDate() {
    return rateDate;
  }

  public BigDecimal getRate() {
    return rate;
  }

  public Optional<String> getSource() {
    return Optional.ofNullable(source);
  }
}
