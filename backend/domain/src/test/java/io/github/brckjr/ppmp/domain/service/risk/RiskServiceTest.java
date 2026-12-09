package io.github.brckjr.ppmp.domain.service.risk;

import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.common.enums.ReferenceIndex;
import io.github.brckjr.ppmp.domain.model.instrument.Instrument;
import io.github.brckjr.ppmp.domain.model.risk.RiskMetrics;
import io.github.brckjr.ppmp.domain.model.valuation.PortfolioValuation;
import io.github.brckjr.ppmp.domain.service.analytics.ReturnStatistics;
import io.github.brckjr.ppmp.domain.testsupport.AnalyticsFixture;
import io.github.brckjr.ppmp.domain.testsupport.PricePath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class RiskServiceTest {

  private static AnalyticsFixture world(int businessDays, boolean withBenchmark) {
    List<LocalDate> days = PricePath.businessDays(LocalDate.parse("2026-01-05"), businessDays);
    AnalyticsFixture world = new AnalyticsFixture(days.getLast(), Currency.USD);
    Instrument stock = world.instrument("RSK", "USD", "STOCK", "TECHNOLOGY", "US");
    Instrument index = withBenchmark ? world.instrument("^NDX", "USD", "INDEX", null, "US") : null;
    world.buy(days.getFirst().toString(), stock, "10", "100", Currency.USD);
    PricePath.closes(days).forEach((day, close) -> {
      world.close(stock, day.toString(), close);
      if (index != null) {
        world.close(index, day.toString(), close);
      }
    });
    return world;
  }

  @Test
  @DisplayName("Should compute volatility, Sharpe ratio, drawdown, VaR and beta from daily returns")
  void computesRiskMetrics() {
    AnalyticsFixture world = world(60, true);
    PortfolioValuation valuation = world.valuationService().valuate(world.userId);
    double[] returns = valuation.dailyReturns();

    RiskMetrics metrics = new RiskService(world.valuationService(), world.benchmarkService())
        .getRiskMetrics(world.userId, ReferenceIndex.NASDAQ_100);

    assertThat(metrics.sufficientData()).isTrue();
    assertThat(metrics.observations()).isEqualTo(59);
    assertThat(metrics.portfolioVolatilityPct().doubleValue())
        .isCloseTo(ReturnStatistics.annualizedVolatility(returns) * 100, within(1e-4));
    assertThat(metrics.sharpeRatio().doubleValue()).isCloseTo(ReturnStatistics.sharpeRatio(returns, 0.02), within(1e-4));
    assertThat(metrics.maxDrawdownPct().signum()).isNegative();
    assertThat(metrics.valueAtRisk95Pct().doubleValue()).isCloseTo(2.0, within(1e-4));
    assertThat(metrics.valueAtRisk95Amount())
        .isEqualByComparingTo(valuation.currentValue().multiply(new BigDecimal("0.02")).setScale(2, java.math.RoundingMode.HALF_EVEN));
    assertThat(metrics.beta()).isEqualByComparingTo("1");
    assertThat(metrics.riskScoreLabel()).isEqualTo(RiskService.riskLabel(metrics.portfolioVolatilityPct().doubleValue()));
    assertThat(metrics.currency()).isEqualTo(Currency.USD);
    assertThat(metrics.warnings()).isEmpty();
  }

  @Test
  @DisplayName("Should leave beta empty without benchmark prices")
  void noBetaWithoutBenchmark() {
    AnalyticsFixture world = world(30, false);

    RiskMetrics metrics = new RiskService(world.valuationService(), world.benchmarkService())
        .getRiskMetrics(world.userId, ReferenceIndex.SP_500);

    assertThat(metrics.sufficientData()).isTrue();
    assertThat(metrics.beta()).isNull();
    assertThat(metrics.warnings()).anyMatch(warning -> warning.contains("^GSPC"));
  }

  @Test
  @DisplayName("Should report insufficient data for a short history")
  void insufficientData() {
    AnalyticsFixture world = world(10, true);

    RiskMetrics metrics = new RiskService(world.valuationService(), world.benchmarkService())
        .getRiskMetrics(world.userId, ReferenceIndex.NASDAQ_100);

    assertThat(metrics.sufficientData()).isFalse();
    assertThat(metrics.observations()).isEqualTo(9);
    assertThat(metrics.portfolioVolatilityPct()).isNull();
    assertThat(metrics.riskScoreLabel()).isEqualTo("Insufficient data");
  }

  @Test
  @DisplayName("Should label the risk by annualized volatility")
  void riskLabels() {
    assertThat(RiskService.riskLabel(8)).isEqualTo("Conservative");
    assertThat(RiskService.riskLabel(15)).isEqualTo("Balanced");
    assertThat(RiskService.riskLabel(20)).isEqualTo("Aggressive");
    assertThat(RiskService.riskLabel(35)).isEqualTo("High");
  }
}
