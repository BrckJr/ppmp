package io.github.brckjr.ppmp.api.instrument.dto;

import io.github.brckjr.ppmp.common.annotation.Required;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PriceImportRequestDto(
  @Size(max = 50) String source,
  @Required @Size(min = 1, max = 20000) List<@Valid PriceQuoteDto> prices
) {
}
