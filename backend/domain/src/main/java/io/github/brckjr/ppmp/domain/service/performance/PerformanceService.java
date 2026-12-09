package io.github.brckjr.ppmp.domain.service.performance;

import io.github.brckjr.ppmp.common.enums.ReferenceIndex;
import io.github.brckjr.ppmp.common.enums.TimeRange;
import io.github.brckjr.ppmp.domain.model.performance.DrawdownPoint;
import io.github.brckjr.ppmp.domain.model.performance.PerformanceMetrics;
import io.github.brckjr.ppmp.domain.model.performance.PerformancePoint;
import io.github.brckjr.ppmp.domain.model.performance.RollingVolPoint;
import io.github.brckjr.ppmp.domain.model.valuation.PortfolioValuation;
import io.github.brckjr.ppmp.domain.model.valuation.ValuationPoint;
import io.github.brckjr.ppmp.domain.service.analytics.AnalyticsNumbers;
import io.github.brckjr.ppmp.domain.service.analytics.BenchmarkService;
import io.github.brckjr.ppmp.domain.service.analytics.ReturnStatistics;
import io.github.brckjr.ppmp.domain.service.valuation.PortfolioValuationService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.UUID;

/** Time-weighted performance against a benchmark, drawdowns and rolling volatility for a time range. */
@ApplicationScoped
public class PerformanceService {

  /** About six months of business days. */
  static final int ROLLING_WINDOW = 126;
  /** About one month of business days before a rolling value is shown. */
  static final int ROLLING_MIN_OBSERVATIONS = 21;

  private final PortfolioValuationService valuationService;
  private final BenchmarkService benchmarkService;

  @Inject
  public PerformanceService(PortfolioValuationService valuationService, BenchmarkService benchmarkService) {
    this.valuationService = valuationService;
    this.benchmarkService = benchmarkService;
  }

  public PerformanceMetrics getPerformance(UUID userId, TimeRange range, ReferenceIndex benchmark) {
    Objects.requireNonNull(userId, "User id cannot be null");
    TimeRange timeRange = range == null ? TimeRange.ONE_Y : range;
    ReferenceIndex reference = benchmark == null ? ReferenceIndex.SP_500 : benchmark;
    PortfolioValuation valuation = valuationService.valuate(userId);
    if (valuation.isEmpty()) {
      return new PerformanceMetrics(reference, timeRange, valuation.baseCurrency(), List.of(), List.of(), List.of(),
          null, null, false, List.of());
    }

    List<ValuationPoint> points = valuation.points();
    LocalDate from = rangeStart(timeRange, valuation.latest().date());
    int first = 0;
    while (first < points.size() - 1 && points.get(first).date().isBefore(from)) {
      first++;
    }
    List<ValuationPoint> inRange = points.subList(first, points.size());
    double baseIndex = inRange.getFirst().twrIndex();

    NavigableMap<LocalDate, Double> levels = benchmarkService.levels(reference, inRange.getFirst().date(), valuation.latest().date());
    Double baseLevel = level(levels, inRange.getFirst().date());
    boolean benchmarkAvailable = baseLevel != null && baseLevel > 0;

    List<PerformancePoint> curve = new ArrayList<>(inRange.size());
    double[] indices = new double[inRange.size()];
    for (int i = 0; i < inRange.size(); i++) {
      ValuationPoint point = inRange.get(i);
      indices[i] = point.twrIndex();
      Double benchmarkLevel = benchmarkAvailable ? level(levels, point.date()) : null;
      curve.add(new PerformancePoint(
          point.date(),
          point.value(),
          AnalyticsNumbers.percent(point.twrIndex() / baseIndex - 1),
          benchmarkLevel == null ? null : AnalyticsNumbers.percent(benchmarkLevel / baseLevel - 1)
      ));
    }

    double[] drawdowns = ReturnStatistics.drawdowns(indices);
    List<DrawdownPoint> drawdownSeries = new ArrayList<>(inRange.size());
    for (int i = 0; i < inRange.size(); i++) {
      drawdownSeries.add(new DrawdownPoint(inRange.get(i).date(), AnalyticsNumbers.percent(drawdowns[i])));
    }

    // Computed over the full history so the window is already filled at the start of the range
    double[] rolling = ReturnStatistics.rollingVolatility(valuation.dailyReturns(), ROLLING_WINDOW, ROLLING_MIN_OBSERVATIONS);
    List<RollingVolPoint> rollingVol = new ArrayList<>();
    for (int i = Math.max(first, 1); i < points.size(); i++) {
      double volatility = rolling[i - 1];
      if (!Double.isNaN(volatility)) {
        rollingVol.add(new RollingVolPoint(points.get(i).date(), AnalyticsNumbers.percent(volatility)));
      }
    }

    List<String> warnings = new ArrayList<>(valuation.warnings());
    if (!benchmarkAvailable) {
      warnings.add("No prices for the benchmark " + reference.getDisplayName() + " (global instrument " + reference.getTicker()
          + ") in this range.");
    }
    PerformancePoint last = curve.getLast();
    return new PerformanceMetrics(reference, timeRange, valuation.baseCurrency(), curve, drawdownSeries, rollingVol,
        last.portfolioReturnPct(), last.benchmarkReturnPct(), benchmarkAvailable, List.copyOf(warnings));
  }

  static LocalDate rangeStart(TimeRange range, LocalDate end) {
    return switch (range) {
      case ONE_M -> end.minusMonths(1);
      case THREE_M -> end.minusMonths(3);
      case SIX_M -> end.minusMonths(6);
      case YTD -> end.withDayOfYear(1);
      case ONE_Y -> end.minusYears(1);
      case FIVE_Y -> end.minusYears(5);
      case MAX -> LocalDate.MIN;
    };
  }

  /** Last known level on or before the date. */
  private static Double level(NavigableMap<LocalDate, Double> levels, LocalDate date) {
    Map.Entry<LocalDate, Double> entry = levels.floorEntry(date);
    return entry == null ? null : entry.getValue();
  }
}
