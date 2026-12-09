package io.github.brckjr.ppmp.domain.service.analytics;

import java.util.Arrays;

/**
 * Statistics over daily (business-day) return series. Uses {@code double} on purpose: these are statistical
 * estimates, not ledger amounts. Returns are simple returns as fractions (0.01 = +1 %).
 */
public final class ReturnStatistics {

  /** Business days per year used for annualization. */
  public static final int TRADING_DAYS_PER_YEAR = 252;

  private ReturnStatistics() {
  }

  public static double mean(double[] values) {
    if (values.length == 0) {
      return Double.NaN;
    }
    double sum = 0;
    for (double value : values) {
      sum += value;
    }
    return sum / values.length;
  }

  /** Sample standard deviation (n - 1); NaN for fewer than two values. */
  public static double standardDeviation(double[] values) {
    if (values.length < 2) {
      return Double.NaN;
    }
    double mean = mean(values);
    double sumSquares = 0;
    for (double value : values) {
      sumSquares += (value - mean) * (value - mean);
    }
    return Math.sqrt(sumSquares / (values.length - 1));
  }

  public static double annualizedVolatility(double[] dailyReturns) {
    return standardDeviation(dailyReturns) * Math.sqrt(TRADING_DAYS_PER_YEAR);
  }

  /** Arithmetic mean daily return × 252. */
  public static double annualizedMeanReturn(double[] dailyReturns) {
    return mean(dailyReturns) * TRADING_DAYS_PER_YEAR;
  }

  /** (annualized mean return − risk-free rate) / annualized volatility; NaN if the volatility is zero. */
  public static double sharpeRatio(double[] dailyReturns, double annualRiskFreeRate) {
    double volatility = annualizedVolatility(dailyReturns);
    if (!(volatility > 0)) {
      return Double.NaN;
    }
    return (annualizedMeanReturn(dailyReturns) - annualRiskFreeRate) / volatility;
  }

  /** Decline of each index level from its running peak (≤ 0), e.g. -0.2 = 20 % below the peak. */
  public static double[] drawdowns(double[] indexLevels) {
    double[] result = new double[indexLevels.length];
    double peak = Double.NEGATIVE_INFINITY;
    for (int i = 0; i < indexLevels.length; i++) {
      peak = Math.max(peak, indexLevels[i]);
      result[i] = peak > 0 ? indexLevels[i] / peak - 1 : 0;
    }
    return result;
  }

  /** Largest decline from a peak (≤ 0); 0 for an empty or never-falling series. */
  public static double maxDrawdown(double[] indexLevels) {
    double worst = 0;
    for (double drawdown : drawdowns(indexLevels)) {
      worst = Math.min(worst, drawdown);
    }
    return worst;
  }

  /** Cov(portfolio, benchmark) / Var(benchmark) over paired observations; NaN if not computable. */
  public static double beta(double[] portfolioReturns, double[] benchmarkReturns) {
    if (portfolioReturns.length != benchmarkReturns.length) {
      throw new IllegalArgumentException("Return series must have the same length");
    }
    int n = portfolioReturns.length;
    if (n < 2) {
      return Double.NaN;
    }
    double meanPortfolio = mean(portfolioReturns);
    double meanBenchmark = mean(benchmarkReturns);
    double covariance = 0;
    double variance = 0;
    for (int i = 0; i < n; i++) {
      covariance += (portfolioReturns[i] - meanPortfolio) * (benchmarkReturns[i] - meanBenchmark);
      variance += (benchmarkReturns[i] - meanBenchmark) * (benchmarkReturns[i] - meanBenchmark);
    }
    return variance > 0 ? covariance / variance : Double.NaN;
  }

  /**
   * Historical one-day Value-at-Risk as a positive loss fraction: the empirical (1 − confidence) quantile of the
   * returns, taken as the k-th smallest return with k = floor((1 − confidence) · n). Never negative.
   */
  public static double historicalValueAtRisk(double[] dailyReturns, double confidence) {
    if (dailyReturns.length == 0) {
      return Double.NaN;
    }
    if (confidence <= 0 || confidence >= 1) {
      throw new IllegalArgumentException("Confidence must be between 0 and 1");
    }
    double[] sorted = dailyReturns.clone();
    Arrays.sort(sorted);
    int index = (int) Math.floor((1 - confidence) * sorted.length);
    index = Math.min(Math.max(index, 0), sorted.length - 1);
    return Math.max(0, -sorted[index]);
  }

  /**
   * Annualized volatility over a trailing window ending at each position; NaN where fewer than
   * {@code minObservations} returns are available.
   */
  public static double[] rollingVolatility(double[] dailyReturns, int window, int minObservations) {
    double[] result = new double[dailyReturns.length];
    for (int i = 0; i < dailyReturns.length; i++) {
      int from = Math.max(0, i - window + 1);
      int count = i - from + 1;
      result[i] = count < minObservations ? Double.NaN : annualizedVolatility(Arrays.copyOfRange(dailyReturns, from, i + 1));
    }
    return result;
  }
}
