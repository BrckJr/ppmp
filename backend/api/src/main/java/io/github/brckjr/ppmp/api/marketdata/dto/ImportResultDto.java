package io.github.brckjr.ppmp.api.marketdata.dto;

import io.github.brckjr.ppmp.common.annotation.Required;

public record ImportResultDto(
  @Required Integer created,
  @Required Integer updated
) {
}
