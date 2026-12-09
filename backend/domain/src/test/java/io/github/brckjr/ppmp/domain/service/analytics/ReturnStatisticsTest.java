package io.github.brckjr.ppmp.domain.service.analytics;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ReturnStatisticsTest {

  private static final double EPS = 1e-12;

  @Test
  @DisplayName("Should compute mean, sample standard deviation and annualized volatility")
  void meanAndVolatility() {
    double[] returns = {0.01, -0.02, 0.03, 0.00};

    assertThat(ReturnStatistics.mean(returns)).isCloseTo(0.005, within(EPS));
    // Sample variance: (0.000025 + 0.000625 + 0.000625 + 0.000025) / 3
    double std = Math.sqrt(0.0013 / 3);
    assertThat(ReturnStatistics.standardDeviation(returns)).isCloseTo(std, within(EPS));
    assertThat(ReturnStatistics.annualizedVolatility(returns)).isCloseTo(std * Math.sqrt(252), within(EPS));
    assertThat(ReturnStatistics.standardDeviation(new double[] {0.01})).isNaN();
  }

  @Test
  @DisplayName("Should compute the Sharpe ratio and return NaN without volatility")
  void sharpeRatio() {
    double[] returns = {0.01, -0.02, 0.03, 0.00};
    double expected = (0.005 * 252 - 0.02) / ReturnStatistics.annualizedVolatility(returns);

    assertThat(ReturnStatistics.sharpeRatio(returns, 0.02)).isCloseTo(expected, within(EPS));
    assertThat(ReturnStatistics.sharpeRatio(new double[] {0.01, 0.01, 0.01}, 0.02)).isNaN();
  }

  @Test
  @DisplayName("Should measure drawdowns from the running peak")
  void drawdowns() {
    double[] index = {1.0, 1.2, 0.9, 1.1, 1.3, 1.17};

    assertThat(ReturnStatistics.drawdowns(index)).containsExactly(new double[] {0, 0, -0.25, 1.1 / 1.2 - 1, 0, -0.1}, within(EPS));
    assertThat(ReturnStatistics.maxDrawdown(index)).isCloseTo(-0.25, within(EPS));
    assertThat(ReturnStatistics.maxDrawdown(new double[] {1, 2, 3})).isZero();
  }

  @Test
  @DisplayName("Should compute beta as covariance over benchmark variance")
  void beta() {
    double[] benchmark = {0.01, -0.02, 0.015, 0.005, -0.01};
    double[] doubled = {0.02, -0.04, 0.03, 0.01, -0.02};

    assertThat(ReturnStatistics.beta(doubled, benchmark)).isCloseTo(2.0, within(EPS));
    assertThat(ReturnStatistics.beta(benchmark, benchmark)).isCloseTo(1.0, within(EPS));
    assertThat(ReturnStatistics.beta(doubled, new double[] {0.01, 0.01, 0.01, 0.01, 0.01})).isNaN();
  }

  @Test
  @DisplayName("Should take the historical VaR from the empirical lower quantile")
  void historicalValueAtRisk() {
    double[] returns = new double[100];
    for (int i = 0; i < 100; i++) {
      returns[i] = (i - 50) / 1000.0; // -0.050 … +0.049
    }

    // k = floor(0.05 * 100) = 5 → sixth smallest return = -0.045
    assertThat(ReturnStatistics.historicalValueAtRisk(returns, 0.95)).isCloseTo(0.045, within(EPS));
    assertThat(ReturnStatistics.historicalValueAtRisk(new double[] {0.01, 0.02}, 0.95)).isZero();
  }

  @Test
  @DisplayName("Should only report rolling volatility once enough observations exist")
  void rollingVolatility() {
    double[] returns = {0.01, -0.01, 0.02, -0.02, 0.01};

    double[] rolling = ReturnStatistics.rollingVolatility(returns, 3, 2);

    assertThat(rolling[0]).isNaN();
    assertThat(rolling[1]).isCloseTo(ReturnStatistics.annualizedVolatility(new double[] {0.01, -0.01}), within(EPS));
    assertThat(rolling[4]).isCloseTo(ReturnStatistics.annualizedVolatility(new double[] {0.02, -0.02, 0.01}), within(EPS));
  }
}
