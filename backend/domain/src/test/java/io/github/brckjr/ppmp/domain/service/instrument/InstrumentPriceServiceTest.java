package io.github.brckjr.ppmp.domain.service.instrument;

import io.github.brckjr.ppmp.common.enums.UserRole;
import io.github.brckjr.ppmp.domain.model.instrument.Instrument;
import io.github.brckjr.ppmp.domain.model.instrument.InstrumentPrice;
import io.github.brckjr.ppmp.domain.model.marketdata.ImportResult;
import io.github.brckjr.ppmp.domain.model.marketdata.PriceQuote;
import io.github.brckjr.ppmp.domain.model.shared.Actor;
import io.github.brckjr.ppmp.domain.service.auth.AccessDeniedException;
import io.github.brckjr.ppmp.domain.testsupport.InMemoryInstrumentPriceRepository;
import io.github.brckjr.ppmp.domain.testsupport.InMemoryInstrumentRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InstrumentPriceServiceTest {

  private static final Actor ADMIN = new Actor(UUID.randomUUID(), UserRole.ADMIN);
  private static final Actor ALICE = Actor.user(UUID.randomUUID());
  private static final Actor BOB = Actor.user(UUID.randomUUID());
  private static final LocalDate DAY_1 = LocalDate.parse("2026-03-02");
  private static final LocalDate DAY_2 = LocalDate.parse("2026-03-03");

  private final InMemoryInstrumentRepository instruments = new InMemoryInstrumentRepository();
  private final InMemoryInstrumentPriceRepository prices = new InMemoryInstrumentPriceRepository();
  private final InstrumentPriceService service = new InstrumentPriceService(prices, instruments);
  private final Instrument global = instruments.persist(Instrument.create("Apple", "AAPL", "USD", null, null, null, null, null, "STOCK"));
  private final Instrument alices = instruments.persist(Instrument.create("Fund", "FUND", "EUR", null, null, null, null, null, "ETF", ALICE.userId()));

  @Test
  void importsNewPricesInTheInstrumentCurrencyAndReplacesExistingDays() {
    ImportResult first = service.importPrices(ADMIN, global.getId(), List.of(PriceQuote.ofClose(DAY_1, decimal("100")), PriceQuote.ofClose(DAY_2, decimal("101"))), null);
    ImportResult second = service.importPrices(ADMIN, global.getId(), List.of(PriceQuote.ofClose(DAY_2, decimal("102.123456"))), "csv");

    assertThat(first).isEqualTo(new ImportResult(2, 0));
    assertThat(second).isEqualTo(new ImportResult(0, 1));
    List<InstrumentPrice> stored = service.getPrices(ALICE.userId(), global.getId(), null, null).orElseThrow();
    assertThat(stored).hasSize(2);
    InstrumentPrice latest = service.getLatestPrice(ALICE.userId(), global.getId()).orElseThrow();
    assertThat(latest.getClose()).isEqualByComparingTo("102.123456");
    assertThat(latest.getOpen()).isEqualByComparingTo("102.123456");
    assertThat(latest.getVolume()).isZero();
    assertThat(latest.getCurrency()).isEqualTo("USD");
    assertThat(latest.getSource()).contains("csv");
    assertThat(stored.get(0).getSource()).contains("manual");
  }

  @Test
  void globalPricesAreAdminOnlyAndPrivatePricesOwnerOnly() {
    List<PriceQuote> quotes = List.of(PriceQuote.ofClose(DAY_1, decimal("10")));

    assertThatThrownBy(() -> service.importPrices(ALICE, global.getId(), quotes, null)).isInstanceOf(AccessDeniedException.class);
    assertThatThrownBy(() -> service.importPrices(BOB, alices.getId(), quotes, null)).isInstanceOf(NoSuchElementException.class);
    assertThatThrownBy(() -> service.importPrices(ADMIN, alices.getId(), quotes, null)).isInstanceOf(NoSuchElementException.class);
    assertThat(service.importPrices(ALICE, alices.getId(), quotes, null).created()).isEqualTo(1);
    assertThat(prices.count()).isEqualTo(1);
  }

  @Test
  void pricesOfPrivateInstrumentsAreInvisibleToOthers() {
    service.importPrices(ALICE, alices.getId(), List.of(PriceQuote.ofClose(DAY_1, decimal("10"))), null);

    assertThat(service.getPrices(BOB.userId(), alices.getId(), null, null)).isEmpty();
    assertThat(service.getLatestPrice(BOB.userId(), alices.getId())).isEmpty();
    assertThat(service.getPrices(ALICE.userId(), alices.getId(), null, null)).hasValueSatisfying(list -> assertThat(list).hasSize(1));
  }

  @Test
  void validatesAllRowsBeforeWriting() {
    List<PriceQuote> duplicateDays = List.of(PriceQuote.ofClose(DAY_1, decimal("10")), PriceQuote.ofClose(DAY_1, decimal("11")));

    assertThatThrownBy(() -> service.importPrices(ADMIN, global.getId(), duplicateDays, null)).isInstanceOf(IllegalArgumentException.class);
    assertThat(prices.count()).isZero();
    assertThatThrownBy(() -> PriceQuote.ofClose(DAY_1, decimal("-1"))).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new PriceQuote(DAY_1, null, decimal("5"), decimal("6"), decimal("5.5"), null, null))
      .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.importPrices(ADMIN, global.getId(), List.of(), "x".repeat(51))).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void rejectsInvalidDateRanges() {
    assertThatThrownBy(() -> service.getPrices(ALICE.userId(), global.getId(), DAY_2, DAY_1)).isInstanceOf(IllegalArgumentException.class);
  }

  private static BigDecimal decimal(String value) {
    return new BigDecimal(value);
  }
}
