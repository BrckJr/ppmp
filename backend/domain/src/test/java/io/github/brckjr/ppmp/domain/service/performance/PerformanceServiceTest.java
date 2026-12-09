package io.github.brckjr.ppmp.domain.service.performance;

import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.common.enums.ReferenceIndex;
import io.github.brckjr.ppmp.common.enums.TimeRange;
import io.github.brckjr.ppmp.domain.model.instrument.Instrument;
import io.github.brckjr.ppmp.domain.model.performance.PerformanceMetrics;
import io.github.brckjr.ppmp.domain.model.performance.PerformancePoint;
import io.github.brckjr.ppmp.domain.testsupport.AnalyticsFixture;
import io.github.brckjr.ppmp.domain.testsupport.PricePath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PerformanceServiceTest {

  private static final List<LocalDate> DAYS = PricePath.businessDays(LocalDate.parse("2026-01-05"), 60);
  private static final LocalDate TODAY = DAYS.getLast();

  /** Fully invested in one stock that moves exactly like the S&P 500 instrument. */
  private static AnalyticsFixture trackingWorld(boolean withBenchmark) {
    AnalyticsFixture world = new AnalyticsFixture(TODAY, Currency.USD);
    Instrument stock = world.instrument("TRK", "USD", "STOCK", "TECHNOLOGY", "US");
    Instrument index = withBenchmark ? world.instrument("^GSPC", "USD", "INDEX", null, "US") : null;
    Map<LocalDate, String> closes = PricePath.closes(DAYS);
    world.buy(DAYS.getFirst().toString(), stock, "10", "100", Currency.USD);
    closes.forEach((day, close) -> {
      world.close(stock, day.toString(), close);
      if (index != null) {
        world.close(index, day.toString(), close);
      }
    });
    return world;
  }

  @Test
  @DisplayName("Should compare the time-weighted return with the benchmark within the range")
  void comparesWithBenchmark() {
    AnalyticsFixture world = trackingWorld(true);
    PerformanceService service = new PerformanceService(world.valuationService(), world.benchmarkService());

    PerformanceMetrics metrics = service.getPerformance(world.userId, TimeRange.ONE_M, ReferenceIndex.SP_500);

    LocalDate from = TODAY.minusMonths(1);
    assertThat(metrics.equityCurve()).allSatisfy(point -> assertThat(point.date()).isAfterOrEqualTo(from));
    assertThat(metrics.equityCurve().getFirst().portfolioReturnPct()).isEqualByComparingTo("0");
    assertThat(metrics.benchmarkAvailable()).isTrue();
    for (PerformancePoint point : metrics.equityCurve()) {
      assertThat(point.portfolioReturnPct()).isEqualByComparingTo(point.benchmarkReturnPct());
    }
    assertThat(metrics.portfolioReturnPct()).isEqualByComparingTo(metrics.benchmarkReturnPct());
    assertThat(metrics.drawdownSeries()).hasSameSizeAs(metrics.equityCurve())
        .allSatisfy(point -> assertThat(point.dd().signum()).isLessThanOrEqualTo(0));
    // The window is filled from history before the range, so every point in the range has a value
    assertThat(metrics.rollingVol()).hasSameSizeAs(metrics.equityCurve());
    assertThat(metrics.warnings()).isEmpty();
  }

  @Test
  @DisplayName("Should flag a missing benchmark and still report the portfolio")
  void missingBenchmark() {
    AnalyticsFixture world = trackingWorld(false);
    PerformanceService service = new PerformanceService(world.valuationService(), world.benchmarkService());

    PerformanceMetrics metrics = service.getPerformance(world.userId, TimeRange.MAX, ReferenceIndex.MSCI_WORLD);

    assertThat(metrics.equityCurve()).hasSize(DAYS.size());
    assertThat(metrics.benchmarkAvailable()).isFalse();
    assertThat(metrics.benchmarkReturnPct()).isNull();
    assertThat(metrics.equityCurve()).allSatisfy(point -> assertThat(point.benchmarkReturnPct()).isNull());
    assertThat(metrics.warnings()).anyMatch(warning -> warning.contains("URTH"));
    // Only 59 returns: the first 20 points have no rolling value yet
    assertThat(metrics.rollingVol()).hasSize(DAYS.size() - PerformanceService.ROLLING_MIN_OBSERVATIONS);
  }

  @Test
  @DisplayName("Should derive range starts from the last valuation date")
  void rangeStarts() {
    LocalDate end = LocalDate.parse("2026-05-15");

    assertThat(PerformanceService.rangeStart(TimeRange.YTD, end)).isEqualTo(LocalDate.parse("2026-01-01"));
    assertThat(PerformanceService.rangeStart(TimeRange.SIX_M, end)).isEqualTo(LocalDate.parse("2025-11-15"));
    assertThat(PerformanceService.rangeStart(TimeRange.FIVE_Y, end)).isEqualTo(LocalDate.parse("2021-05-15"));
  }
}
