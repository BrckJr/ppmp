package io.github.brckjr.ppmp.api.auth.dto;

import io.github.brckjr.ppmp.common.annotation.Required;
import io.github.brckjr.ppmp.common.enums.Currency;

public record UserPreferencesDto(
  @Required Currency baseCurrency
) {
}
