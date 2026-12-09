package io.github.brckjr.ppmp.api.instrument.dto;

import io.github.brckjr.ppmp.common.annotation.Required;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One daily price; only date and close are required (open/high/low default to the close, volume to 0). */
public record PriceQuoteDto(
  @Required LocalDate date,
  @Positive BigDecimal open,
  @Positive BigDecimal high,
  @Positive BigDecimal low,
  @Required @Positive BigDecimal close,
  @Positive BigDecimal adjClose,
  @PositiveOrZero Long volume
) {
}
