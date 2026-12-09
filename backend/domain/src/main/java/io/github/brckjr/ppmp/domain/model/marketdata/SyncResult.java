package io.github.brckjr.ppmp.domain.model.marketdata;

import java.util.List;

/** Outcome of a market data sync run. Failures of single instruments are collected instead of aborting the run. */
public record SyncResult(
    String provider,
    boolean providerEnabled,
    int instrumentsSynced,
    ImportResult prices,
    ImportResult fxRates,
    List<String> errors
) {

  public SyncResult {
    errors = List.copyOf(errors);
  }
}
