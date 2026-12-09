package io.github.brckjr.ppmp.domain.service.fx;

import io.github.brckjr.ppmp.domain.model.fx.FxRate;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static io.github.brckjr.ppmp.common.enums.Currency.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class FxRateTableTest {

  private static final LocalDate JAN_1 = LocalDate.parse("2026-01-01");
  private static final LocalDate JAN_5 = LocalDate.parse("2026-01-05");

  private final FxRateTable table = new FxRateTable(List.of(
    FxRate.create(EUR, USD, JAN_1, new BigDecimal("1.10"), "test"),
    FxRate.create(EUR, USD, JAN_5, new BigDecimal("1.20"), "test"),
    FxRate.create(EUR, CHF, JAN_1, new BigDecimal("0.95"), "test")
  ));

  @Test
  void sameCurrencyIsOne() {
    assertThat(table.rate(GBP, GBP, JAN_1)).hasValue(BigDecimal.ONE);
  }

  @Test
  void usesLatestRateOnOrBeforeTheDayAndEarliestBeforeTheFirstRate() {
    assertThat(table.rate(EUR, USD, LocalDate.parse("2026-01-04")).orElseThrow()).isEqualByComparingTo("1.10");
    assertThat(table.rate(EUR, USD, LocalDate.parse("2026-02-01")).orElseThrow()).isEqualByComparingTo("1.20");
    assertThat(table.rate(EUR, USD, LocalDate.parse("2025-06-01")).orElseThrow()).isEqualByComparingTo("1.10");
  }

  @Test
  void resolvesInverseAndCrossRates() {
    assertThat(table.rate(USD, EUR, JAN_5).orElseThrow()).isEqualByComparingTo(BigDecimal.ONE.divide(new BigDecimal("1.20"), FxRateTable.MATH_CONTEXT));
    // USD -> EUR -> CHF: (1 / 1.20) * 0.95
    assertThat(table.convert(new BigDecimal("120"), USD, CHF, JAN_5).orElseThrow()).isCloseTo(new BigDecimal("95"), within(new BigDecimal("1E-25")));
  }

  @Test
  void isEmptyWhenNoPathExists() {
    assertThat(table.rate(USD, GBP, JAN_5)).isEmpty();
    assertThat(FxRateTable.empty().rate(EUR, USD, JAN_5)).isEmpty();
  }
}
