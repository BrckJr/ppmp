package io.github.brckjr.ppmp.domain.service.dashboard;

import io.github.brckjr.ppmp.common.enums.AssetClass;
import io.github.brckjr.ppmp.domain.model.dashboard.DashboardSummary;
import io.github.brckjr.ppmp.domain.model.dashboard.KpiMetrics;
import io.github.brckjr.ppmp.domain.model.instrument.InstrumentClassification;
import io.github.brckjr.ppmp.domain.model.shared.EquityPoint;
import io.github.brckjr.ppmp.domain.model.shared.allocation.AssetAllocationSlice;
import io.github.brckjr.ppmp.domain.model.shared.allocation.GeographicAllocationSlice;
import io.github.brckjr.ppmp.domain.model.shared.allocation.SectorAllocationSlice;
import io.github.brckjr.ppmp.domain.model.valuation.PortfolioValuation;
import io.github.brckjr.ppmp.domain.model.valuation.ValuationPoint;
import io.github.brckjr.ppmp.domain.model.valuation.ValuedPosition;
import io.github.brckjr.ppmp.domain.service.analytics.AnalyticsNumbers;
import io.github.brckjr.ppmp.domain.service.valuation.PortfolioValuationService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.BiFunction;
import java.util.function.Function;

/** Headline KPIs, value curve and allocations, all in the user's base currency. */
@ApplicationScoped
public class DashboardService {

  private static final MathContext MATH_CONTEXT = MathContext.DECIMAL128;
  private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
  private static final int CURVE_MONTHS = 24;

  private final PortfolioValuationService valuationService;

  @Inject
  public DashboardService(PortfolioValuationService valuationService) {
    this.valuationService = valuationService;
  }

  public DashboardSummary getDashboard(UUID userId) {
    Objects.requireNonNull(userId, "User id cannot be null");
    PortfolioValuation valuation = valuationService.valuate(userId);
    if (valuation.isEmpty()) {
      BigDecimal zero = BigDecimal.ZERO;
      return new DashboardSummary(new KpiMetrics(zero, zero, zero, zero, zero, zero, zero, zero),
          List.of(), List.of(), List.of(), List.of(), valuation.baseCurrency(), List.of());
    }
    return new DashboardSummary(
        kpis(valuation),
        valueCurve(valuation),
        allocation(valuation, AssetClass.CASH, position -> InstrumentClassification.assetClass(position.instrument()), AssetAllocationSlice::new),
        allocation(valuation, null, position -> InstrumentClassification.sector(position.instrument()), SectorAllocationSlice::new),
        allocation(valuation, null, position -> InstrumentClassification.region(position.instrument()), GeographicAllocationSlice::new),
        valuation.baseCurrency(),
        valuation.warnings()
    );
  }

  private static KpiMetrics kpis(PortfolioValuation valuation) {
    List<ValuationPoint> points = valuation.points();
    ValuationPoint latest = valuation.latest();
    ValuationPoint previous = points.size() > 1 ? points.get(points.size() - 2) : null;

    double cumulativeReturn = latest.twrIndex() - 1;
    long days = ChronoUnit.DAYS.between(points.getFirst().date(), latest.date());
    // Annualize only from one year on; shorter periods would extrapolate noise
    double annualized = days >= 365 ? Math.pow(latest.twrIndex(), 365.0 / days) - 1 : cumulativeReturn;
    BigDecimal dailyProfit = previous == null
        ? BigDecimal.ZERO
        : latest.value().subtract(previous.value()).subtract(latest.externalFlow());

    return new KpiMetrics(
        latest.value(),
        orZero(AnalyticsNumbers.percent(cumulativeReturn)),
        dailyProfit,
        orZero(AnalyticsNumbers.percent(previous == null ? 0 : latest.dailyReturn())),
        latest.value().subtract(latest.netContributions()),
        orZero(AnalyticsNumbers.percent(annualized)),
        latest.cash(),
        latest.netContributions()
    );
  }

  private static List<EquityPoint> valueCurve(PortfolioValuation valuation) {
    var from = valuation.latest().date().minusMonths(CURVE_MONTHS);
    return valuation.points().stream()
        .filter(point -> !point.date().isBefore(from))
        .map(point -> new EquityPoint(point.date(), point.value(), valuation.baseCurrency()))
        .toList();
  }

  /**
   * Percent of the total value per class; positions without classification or without a convertible value are
   * left out. With a {@code cashKey} the cash balance is shown as its own slice.
   */
  private static <K extends Enum<K>, S> List<S> allocation(
      PortfolioValuation valuation,
      K cashKey,
      Function<ValuedPosition, Optional<K>> classifier,
      BiFunction<K, BigDecimal, S> sliceFactory
  ) {
    BigDecimal total = valuation.currentValue();
    if (total.signum() <= 0) {
      return List.of();
    }
    Map<K, BigDecimal> byClass = new LinkedHashMap<>();
    for (ValuedPosition position : valuation.positions()) {
      if (position.marketValue() != null) {
        classifier.apply(position).ifPresent(key -> byClass.merge(key, position.marketValue(), BigDecimal::add));
      }
    }
    if (cashKey != null && valuation.latest().cash().signum() > 0) {
      byClass.merge(cashKey, valuation.latest().cash(), BigDecimal::add);
    }
    return byClass.entrySet().stream()
        .filter(entry -> entry.getValue().signum() > 0)
        .sorted(Map.Entry.<K, BigDecimal>comparingByValue().reversed())
        .map(entry -> sliceFactory.apply(entry.getKey(),
            entry.getValue().multiply(HUNDRED, MATH_CONTEXT).divide(total, MATH_CONTEXT).setScale(2, RoundingMode.HALF_EVEN)))
        .toList();
  }

  private static BigDecimal orZero(BigDecimal value) {
    return value == null ? BigDecimal.ZERO : value;
  }
}
