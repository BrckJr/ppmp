package io.github.brckjr.ppmp.domain.service.fx;

import io.github.brckjr.ppmp.common.enums.UserRole;
import io.github.brckjr.ppmp.domain.model.fx.FxRate;
import io.github.brckjr.ppmp.domain.model.marketdata.ImportResult;
import io.github.brckjr.ppmp.domain.model.shared.Actor;
import io.github.brckjr.ppmp.domain.service.auth.AccessDeniedException;
import io.github.brckjr.ppmp.domain.testsupport.InMemoryFxRateRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static io.github.brckjr.ppmp.common.enums.Currency.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FxServiceTest {

  private static final Actor ADMIN = new Actor(UUID.randomUUID(), UserRole.ADMIN);
  private static final LocalDate DAY_1 = LocalDate.parse("2026-03-02");
  private static final LocalDate DAY_2 = LocalDate.parse("2026-03-03");

  private final InMemoryFxRateRepository repository = new InMemoryFxRateRepository();
  private final FxService service = new FxService(repository);

  @Test
  void importsRatesAndReplacesExistingDays() {
    ImportResult first = service.importRates(ADMIN, List.of(rate(EUR, USD, DAY_1, "1.10"), rate(EUR, USD, DAY_2, "1.11"), rate(EUR, CHF, DAY_1, "0.95")));
    ImportResult second = service.importRates(ADMIN, List.of(rate(EUR, USD, DAY_2, "1.12")));

    assertThat(first).isEqualTo(new ImportResult(3, 0));
    assertThat(second).isEqualTo(new ImportResult(0, 1));
    assertThat(service.getRates(EUR, USD, null, null)).extracting(FxRate::getRate)
      .usingElementComparator(BigDecimal::compareTo)
      .containsExactly(new BigDecimal("1.10"), new BigDecimal("1.12"));
    assertThat(service.getRate(USD, EUR, DAY_2).orElseThrow()).isEqualByComparingTo(BigDecimal.ONE.divide(new BigDecimal("1.12"), FxRateTable.MATH_CONTEXT));
    assertThat(service.getLatestRates()).extracting(FxRate::getRateDate).containsExactly(DAY_1, DAY_2);
  }

  @Test
  void onlyAdminsImportAndDuplicatesAreRejectedBeforeWriting() {
    assertThatThrownBy(() -> service.importRates(Actor.user(UUID.randomUUID()), List.of(rate(EUR, USD, DAY_1, "1.10"))))
      .isInstanceOf(AccessDeniedException.class);
    assertThatThrownBy(() -> service.importRates(ADMIN, List.of(rate(EUR, USD, DAY_1, "1.10"), rate(EUR, USD, DAY_1, "1.20"))))
      .isInstanceOf(IllegalArgumentException.class);
    assertThat(repository.count()).isZero();
  }

  @Test
  void rejectsInvalidRates() {
    assertThatThrownBy(() -> rate(EUR, EUR, DAY_1, "1")).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> rate(EUR, USD, DAY_1, "0")).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.getRates(EUR, USD, DAY_2, DAY_1)).isInstanceOf(IllegalArgumentException.class);
  }

  private static FxRate rate(io.github.brckjr.ppmp.common.enums.Currency base, io.github.brckjr.ppmp.common.enums.Currency quote, LocalDate date, String rate) {
    return FxRate.create(base, quote, date, new BigDecimal(rate), "test");
  }
}
