package io.github.brckjr.ppmp.domain.service.valuation;

import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.domain.model.instrument.Instrument;
import io.github.brckjr.ppmp.domain.model.valuation.PortfolioValuation;
import io.github.brckjr.ppmp.domain.model.valuation.ValuationPoint;
import io.github.brckjr.ppmp.domain.model.valuation.ValuedPosition;
import io.github.brckjr.ppmp.domain.testsupport.AnalyticsFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class PortfolioValuationServiceTest {

  // 2026-01-05 is a Monday
  private static final LocalDate THURSDAY = LocalDate.parse("2026-01-08");

  @Test
  @DisplayName("Should value positions at the latest close and remove external flows from the returns")
  void valuesPositionsAndComputesTimeWeightedReturns() {
    AnalyticsFixture world = new AnalyticsFixture(THURSDAY, Currency.EUR);
    Instrument fund = world.instrument("FUND", "EUR", "ETF", null, "EUROPE");
    world.deposit("2026-01-05", "1000", Currency.EUR);
    world.buy("2026-01-05", fund, "10", "50", Currency.EUR);
    world.close(fund, "2026-01-06", "55");
    world.deposit("2026-01-07", "500", Currency.EUR);
    world.close(fund, "2026-01-08", "60.5");

    PortfolioValuation valuation = world.valuationService().valuate(world.userId);

    List<ValuationPoint> points = valuation.points();
    assertThat(points).extracting(ValuationPoint::date).containsExactly(
        LocalDate.parse("2026-01-05"), LocalDate.parse("2026-01-06"), LocalDate.parse("2026-01-07"), THURSDAY);
    assertThat(points).extracting(point -> point.value().stripTrailingZeros().toPlainString())
        .containsExactly("1000", "1050", "1550", "1605");
    assertThat(points.get(0).dailyReturn()).isZero();
    assertThat(points.get(1).dailyReturn()).isCloseTo(0.05, within(1e-12));
    // The deposit on Wednesday is not a gain
    assertThat(points.get(2).dailyReturn()).isCloseTo(0.0, within(1e-12));
    assertThat(points.get(3).dailyReturn()).isCloseTo(1605.0 / 1550 - 1, within(1e-12));
    assertThat(points.get(3).twrIndex()).isCloseTo(1.05 * 1605.0 / 1550, within(1e-12));
    assertThat(points.get(3).netContributions()).isEqualByComparingTo("1500");
    assertThat(points.get(3).cash()).isEqualByComparingTo("1000");

    ValuedPosition position = valuation.positions().getFirst();
    assertThat(position.quantity()).isEqualByComparingTo("10");
    assertThat(position.marketValue()).isEqualByComparingTo("605");
    assertThat(position.priceFromTrade()).isFalse();
    assertThat(valuation.warnings()).isEmpty();
  }

  @Test
  @DisplayName("Should treat buys without enough cash as implicitly funded and fall back to the trade price")
  void fundsShortfallsImplicitly() {
    AnalyticsFixture world = new AnalyticsFixture(THURSDAY, Currency.EUR);
    Instrument stock = world.instrument("STK", "EUR", "STOCK", "TECHNOLOGY", "US");
    world.buy("2026-01-06", stock, "4", "25", Currency.EUR);

    PortfolioValuation valuation = world.valuationService().valuate(world.userId);

    ValuationPoint latest = valuation.latest();
    assertThat(latest.value()).isEqualByComparingTo("100");
    assertThat(latest.cash()).isEqualByComparingTo("0");
    assertThat(latest.netContributions()).isEqualByComparingTo("100");
    assertThat(valuation.points()).allSatisfy(point -> assertThat(point.dailyReturn()).isZero());
    assertThat(valuation.positions().getFirst().priceFromTrade()).isTrue();
    assertThat(valuation.warnings()).anyMatch(warning -> warning.contains("STK"));
  }

  @Test
  @DisplayName("Should convert into the base currency and leave out currencies without FX rates")
  void convertsCurrencies() {
    AnalyticsFixture world = new AnalyticsFixture(THURSDAY, Currency.EUR);
    Instrument usStock = world.instrument("USS", "USD", "STOCK", "TECHNOLOGY", "US");
    world.fx(Currency.EUR, Currency.USD, "2026-01-01", "1.25");
    world.buy("2026-01-05", usStock, "10", "100", Currency.USD);
    world.close(usStock, "2026-01-07", "125");
    world.deposit("2026-01-05", "300", Currency.GBP);

    PortfolioValuation valuation = world.valuationService().valuate(world.userId);

    // 10 × 125 USD / 1.25 = 1000 EUR; the GBP cash has no rate and is left out
    assertThat(valuation.latest().value()).isEqualByComparingTo("1000");
    assertThat(valuation.latest().netContributions()).isEqualByComparingTo("800");
    assertThat(valuation.missingFxCurrencies()).containsExactly(Currency.GBP);
    assertThat(valuation.complete()).isFalse();
    assertThat(valuation.warnings()).anyMatch(warning -> warning.contains("GBP"));
  }

  @Test
  @DisplayName("Should skip weekends and carry weekend activity into the next business day")
  void skipsWeekends() {
    AnalyticsFixture world = new AnalyticsFixture(LocalDate.parse("2026-01-12"), Currency.EUR);
    world.deposit("2026-01-09", "100", Currency.EUR);
    world.deposit("2026-01-10", "50", Currency.EUR);

    PortfolioValuation valuation = world.valuationService().valuate(world.userId);

    assertThat(valuation.points()).extracting(ValuationPoint::date)
        .containsExactly(LocalDate.parse("2026-01-09"), LocalDate.parse("2026-01-12"));
    assertThat(valuation.latest().externalFlow()).isEqualByComparingTo("50");
    assertThat(valuation.latest().dailyReturn()).isZero();
  }

  @Test
  @DisplayName("Should return an empty valuation for users without transactions")
  void emptyWithoutTransactions() {
    AnalyticsFixture world = new AnalyticsFixture(THURSDAY, Currency.CHF);
    world.deposit("2026-01-05", "100", Currency.EUR);

    PortfolioValuation valuation = world.valuationService().valuate(UUID.randomUUID());

    assertThat(valuation.isEmpty()).isTrue();
    assertThat(valuation.currentValue()).isEqualByComparingTo("0");
  }
}
