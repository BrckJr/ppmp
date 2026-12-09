package io.github.brckjr.ppmp.domain.service.dashboard;

import io.github.brckjr.ppmp.common.enums.AssetClass;
import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.common.enums.Region;
import io.github.brckjr.ppmp.domain.model.dashboard.DashboardSummary;
import io.github.brckjr.ppmp.domain.model.dashboard.KpiMetrics;
import io.github.brckjr.ppmp.domain.model.instrument.Instrument;
import io.github.brckjr.ppmp.domain.model.shared.allocation.AssetAllocationSlice;
import io.github.brckjr.ppmp.domain.model.shared.allocation.GeographicAllocationSlice;
import io.github.brckjr.ppmp.domain.testsupport.AnalyticsFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class DashboardServiceTest {

  @Test
  @DisplayName("Should derive KPIs, value curve and allocations from the valuation")
  void derivesKpisAndAllocations() {
    AnalyticsFixture world = new AnalyticsFixture(LocalDate.parse("2026-01-07"), Currency.EUR);
    Instrument fund = world.instrument("FUND", "EUR", "ETF", null, "EUROPE");
    world.deposit("2026-01-05", "1000", Currency.EUR);
    world.buy("2026-01-05", fund, "10", "50", Currency.EUR);
    world.close(fund, "2026-01-06", "55");
    world.close(fund, "2026-01-07", "56");

    DashboardSummary dashboard = new DashboardService(world.valuationService()).getDashboard(world.userId);

    KpiMetrics kpis = dashboard.kpiMetrics();
    assertThat(kpis.totalPortfolioValue()).isEqualByComparingTo("1060");
    assertThat(kpis.totalPortfolioReturnPct()).isEqualByComparingTo("6");
    assertThat(kpis.dailyTotalPortfolioPL()).isEqualByComparingTo("10");
    assertThat(kpis.dailyTotalPortfolioPLPct()).isEqualByComparingTo("0.9524");
    assertThat(kpis.totalPortfolioGain()).isEqualByComparingTo("60");
    assertThat(kpis.totalPortfolioAnnualizedReturn()).isEqualByComparingTo("6");
    assertThat(kpis.totalPortfolioCashPosition()).isEqualByComparingTo("500");
    assertThat(kpis.totalPortfolioInitialInvested()).isEqualByComparingTo("1000");
    assertThat(dashboard.portfolioValueCurve()).hasSize(3);
    assertThat(dashboard.currency()).isEqualTo(Currency.EUR);
    assertThat(dashboard.assetClassAllocations()).containsExactly(
        new AssetAllocationSlice(AssetClass.ETFS, new BigDecimal("52.83")),
        new AssetAllocationSlice(AssetClass.CASH, new BigDecimal("47.17")));
    assertThat(dashboard.regionAllocations()).containsExactly(new GeographicAllocationSlice(Region.EUROPE, new BigDecimal("52.83")));
    assertThat(dashboard.sectorAllocations()).isEmpty();
  }

  @Test
  @DisplayName("Should return zeros and empty lists without transactions")
  void emptyDashboard() {
    AnalyticsFixture world = new AnalyticsFixture(LocalDate.parse("2026-01-07"), Currency.CHF);

    DashboardSummary dashboard = new DashboardService(world.valuationService()).getDashboard(world.userId);

    assertThat(dashboard.kpiMetrics().totalPortfolioValue()).isEqualByComparingTo("0");
    assertThat(dashboard.portfolioValueCurve()).isEmpty();
    assertThat(dashboard.assetClassAllocations()).isEmpty();
    assertThat(dashboard.currency()).isEqualTo(Currency.CHF);
  }
}
