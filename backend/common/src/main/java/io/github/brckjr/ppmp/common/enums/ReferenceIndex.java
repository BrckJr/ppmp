package io.github.brckjr.ppmp.common.enums;

/**
 * Benchmarks for performance and risk. The levels are read from the prices of the global instrument with
 * {@link #getTicker()} (MSCI World via the iShares MSCI World ETF as a tradable proxy).
 */
public enum ReferenceIndex {
  SP_500("S&P 500", "^GSPC"),
  MSCI_WORLD("MSCI World", "URTH"),
  NASDAQ_100("NASDAQ 100", "^NDX");

  private final String displayName;
  private final String ticker;

  ReferenceIndex(String displayName, String ticker) {
    this.displayName = displayName;
    this.ticker = ticker;
  }

  public String getDisplayName() {
    return this.displayName;
  }

  public String getTicker() {
    return ticker;
  }
}
