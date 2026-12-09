package io.github.brckjr.ppmp.api.auth.dto;

import io.github.brckjr.ppmp.common.annotation.Required;
import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.common.enums.UserRole;

import java.util.UUID;

public record UserDto(
  @Required UUID id,
  @Required String username,
  @Required String email,
  @Required UserRole role,
  @Required Currency baseCurrency
) {
}
