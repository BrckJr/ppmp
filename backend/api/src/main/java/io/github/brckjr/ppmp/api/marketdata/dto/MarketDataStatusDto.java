package io.github.brckjr.ppmp.api.marketdata.dto;

import io.github.brckjr.ppmp.common.annotation.Required;

public record MarketDataStatusDto(
  @Required String provider,
  @Required Boolean providerEnabled
) {
}
