package io.github.brckjr.ppmp.api.marketdata.dto;

import io.github.brckjr.ppmp.common.annotation.Required;

import java.util.List;

public record SyncResultDto(
  @Required String provider,
  @Required Boolean providerEnabled,
  @Required Integer instrumentsSynced,
  @Required ImportResultDto prices,
  @Required ImportResultDto fxRates,
  @Required List<String> errors
) {
}
