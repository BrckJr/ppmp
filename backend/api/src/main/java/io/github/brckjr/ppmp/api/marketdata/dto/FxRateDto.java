package io.github.brckjr.ppmp.api.marketdata.dto;

import io.github.brckjr.ppmp.common.annotation.Required;
import io.github.brckjr.ppmp.common.enums.Currency;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 1 unit of baseCurrency = rate units of quoteCurrency on rateDate. */
public record FxRateDto(
  @Required Currency baseCurrency,
  @Required Currency quoteCurrency,
  @Required LocalDate rateDate,
  @Required @Positive BigDecimal rate,
  @Size(max = 50) String source
) {
}
