package io.github.brckjr.ppmp.persistence.entity;

import io.github.brckjr.ppmp.common.enums.Currency;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "fx_rate", schema = "ppmp")
public class FxRateEntity extends BaseEntity {

  @NotNull
  @Enumerated(EnumType.STRING)
  @Column(name = "base_currency", nullable = false, length = 3)
  private Currency baseCurrency;

  @NotNull
  @Enumerated(EnumType.STRING)
  @Column(name = "quote_currency", nullable = false, length = 3)
  private Currency quoteCurrency;

  @NotNull
  @Column(name = "rate_date", nullable = false)
  private LocalDate rateDate;

  @NotNull
  @Column(name = "rate", nullable = false, precision = 19, scale = 10)
  private BigDecimal rate;

  @Size(max = 50)
  @Column(name = "source", length = 50)
  private String source;

  public Currency getBaseCurrency() {
    return baseCurrency;
  }

  public void setBaseCurrency(Currency baseCurrency) {
    this.baseCurrency = baseCurrency;
  }

  public Currency getQuoteCurrency() {
    return quoteCurrency;
  }

  public void setQuoteCurrency(Currency quoteCurrency) {
    this.quoteCurrency = quoteCurrency;
  }

  public LocalDate getRateDate() {
    return rateDate;
  }

  public void setRateDate(LocalDate rateDate) {
    this.rateDate = rateDate;
  }

  public BigDecimal getRate() {
    return rate;
  }

  public void setRate(BigDecimal rate) {
    this.rate = rate;
  }

  public String getSource() {
    return source;
  }

  public void setSource(String source) {
    this.source = source;
  }
}
