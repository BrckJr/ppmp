package io.github.brckjr.ppmp.domain.service.risk;

import io.github.brckjr.ppmp.common.enums.ReferenceIndex;
import io.github.brckjr.ppmp.domain.model.risk.RiskMetrics;
import io.github.brckjr.ppmp.domain.model.valuation.PortfolioValuation;
import io.github.brckjr.ppmp.domain.model.valuation.ValuationPoint;
import io.github.brckjr.ppmp.domain.service.analytics.AnalyticsNumbers;
import io.github.brckjr.ppmp.domain.service.analytics.BenchmarkService;
import io.github.brckjr.ppmp.domain.service.analytics.ReturnStatistics;
import io.github.brckjr.ppmp.domain.service.valuation.PortfolioValuationService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.UUID;

/** Risk profile from the daily time-weighted returns of the last year (max drawdown: whole history). */
@ApplicationScoped
public class RiskService {

  /** Fewer daily returns than this give no meaningful statistics. */
  static final int MIN_OBSERVATIONS = 20;
  static final double RISK_FREE_RATE = 0.02;
  static final double VAR_CONFIDENCE = 0.95;

  private final PortfolioValuationService valuationService;
  private final BenchmarkService benchmarkService;

  @Inject
  public RiskService(PortfolioValuationService valuationService, BenchmarkService benchmarkService) {
    this.valuationService = valuationService;
    this.benchmarkService = benchmarkService;
  }

  public RiskMetrics getRiskMetrics(UUID userId, ReferenceIndex benchmark) {
    Objects.requireNonNull(userId, "User id cannot be null");
    ReferenceIndex reference = benchmark == null ? ReferenceIndex.SP_500 : benchmark;
    PortfolioValuation valuation = valuationService.valuate(userId);
    List<ValuationPoint> points = valuation.points();
    double[] allReturns = valuation.dailyReturns();
    int windowStart = Math.max(0, allReturns.length - ReturnStatistics.TRADING_DAYS_PER_YEAR);
    double[] returns = Arrays.copyOfRange(allReturns, windowStart, allReturns.length);
    List<String> warnings = new ArrayList<>(valuation.warnings());
    BigDecimal riskFreePct = AnalyticsNumbers.percent(RISK_FREE_RATE);

    if (returns.length < MIN_OBSERVATIONS) {
      warnings.add("At least " + MIN_OBSERVATIONS + " business days of portfolio history are needed for risk figures.");
      return new RiskMetrics(null, null, null, null, null, "Insufficient data", null, valuation.baseCurrency(), reference,
          riskFreePct, returns.length, false, List.copyOf(warnings));
    }

    double volatility = ReturnStatistics.annualizedVolatility(returns);
    double valueAtRisk = ReturnStatistics.historicalValueAtRisk(returns, VAR_CONFIDENCE);
    double[] indices = points.stream().mapToDouble(ValuationPoint::twrIndex).toArray();
    BigDecimal varAmount = valuation.currentValue()
        .multiply(BigDecimal.valueOf(valueAtRisk), MathContext.DECIMAL128)
        .setScale(2, RoundingMode.HALF_EVEN);

    Double beta = beta(points, allReturns, windowStart, reference);
    if (beta == null) {
      warnings.add("Not enough overlapping prices of the benchmark " + reference.getDisplayName() + " (global instrument "
          + reference.getTicker() + ") for a beta.");
    }

    return new RiskMetrics(
        AnalyticsNumbers.percent(volatility),
        AnalyticsNumbers.decimal(ReturnStatistics.sharpeRatio(returns, RISK_FREE_RATE)),
        AnalyticsNumbers.percent(ReturnStatistics.maxDrawdown(indices)),
        beta == null ? null : AnalyticsNumbers.decimal(beta),
        AnalyticsNumbers.percent(valueAtRisk),
        riskLabel(volatility * 100),
        varAmount,
        valuation.baseCurrency(),
        reference,
        riskFreePct,
        returns.length,
        true,
        List.copyOf(warnings)
    );
  }

  /** Beta over the days on which the benchmark has a price on both the day and the previous business day. */
  private Double beta(List<ValuationPoint> points, double[] allReturns, int windowStart, ReferenceIndex reference) {
    // Return i belongs to point i + 1 and the previous point i
    LocalDate from = points.get(windowStart).date();
    NavigableMap<LocalDate, Double> levels = benchmarkService.levels(reference, from, points.getLast().date());
    List<double[]> pairs = new ArrayList<>();
    for (int i = windowStart; i < allReturns.length; i++) {
      Double previous = levels.get(points.get(i).date());
      Double current = levels.get(points.get(i + 1).date());
      if (previous != null && current != null && previous > 0) {
        pairs.add(new double[] {allReturns[i], current / previous - 1});
      }
    }
    if (pairs.size() < MIN_OBSERVATIONS) {
      return null;
    }
    double beta = ReturnStatistics.beta(
        pairs.stream().mapToDouble(pair -> pair[0]).toArray(),
        pairs.stream().mapToDouble(pair -> pair[1]).toArray());
    return Double.isNaN(beta) ? null : beta;
  }

  static String riskLabel(double volatilityPct) {
    if (volatilityPct < 10) {
      return "Conservative";
    }
    if (volatilityPct < 18) {
      return "Balanced";
    }
    if (volatilityPct < 28) {
      return "Aggressive";
    }
    return "High";
  }
}
