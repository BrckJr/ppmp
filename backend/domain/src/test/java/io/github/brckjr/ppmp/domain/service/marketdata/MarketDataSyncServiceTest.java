package io.github.brckjr.ppmp.domain.service.marketdata;

import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.common.enums.UserRole;
import io.github.brckjr.ppmp.domain.model.instrument.Instrument;
import io.github.brckjr.ppmp.domain.model.instrument.InstrumentPrice;
import io.github.brckjr.ppmp.domain.model.marketdata.PriceQuote;
import io.github.brckjr.ppmp.domain.model.marketdata.SyncResult;
import io.github.brckjr.ppmp.domain.model.shared.Actor;
import io.github.brckjr.ppmp.domain.service.auth.AccessDeniedException;
import io.github.brckjr.ppmp.domain.service.fx.FxService;
import io.github.brckjr.ppmp.domain.service.instrument.InstrumentPriceService;
import io.github.brckjr.ppmp.domain.testsupport.InMemoryFxRateRepository;
import io.github.brckjr.ppmp.domain.testsupport.InMemoryInstrumentPriceRepository;
import io.github.brckjr.ppmp.domain.testsupport.InMemoryInstrumentRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MarketDataSyncServiceTest {

  private static final Actor ADMIN = new Actor(UUID.randomUUID(), UserRole.ADMIN);
  private static final LocalDate TODAY = LocalDate.parse("2026-03-10");

  private final InMemoryInstrumentRepository instruments = new InMemoryInstrumentRepository();
  private final InMemoryInstrumentPriceRepository prices = new InMemoryInstrumentPriceRepository();
  private final InMemoryFxRateRepository fxRates = new InMemoryFxRateRepository();
  private final InstrumentPriceService priceService = new InstrumentPriceService(prices, instruments);
  private final FxService fxService = new FxService(fxRates);

  @Test
  void reportsMissingProviderWithoutWriting() {
    SyncResult result = service(new NoMarketDataProvider()).sync(ADMIN);

    assertThat(result.providerEnabled()).isFalse();
    assertThat(result.errors()).hasSize(1);
    assertThat(prices.count()).isZero();
  }

  @Test
  void onlyAdminsMaySync() {
    assertThatThrownBy(() -> service(new NoMarketDataProvider()).sync(Actor.user(UUID.randomUUID())))
      .isInstanceOf(AccessDeniedException.class);
  }

  @Test
  void fetchesMissingDaysOfGlobalInstrumentsOnlyAndCollectsFailures() {
    Instrument apple = instruments.persist(Instrument.create("Apple", "AAPL", "USD", null, null, null, null, null, "STOCK"));
    instruments.persist(Instrument.create("Broken", "BRKN", "USD", null, null, null, null, null, "STOCK"));
    instruments.persist(Instrument.create("Private", "PRIV", "USD", null, null, null, null, null, "ETF", UUID.randomUUID()));
    prices.persist(InstrumentPrice.create(apple, LocalDate.parse("2026-03-05"), BigDecimal.TEN, BigDecimal.TEN, BigDecimal.TEN, BigDecimal.TEN, null, 0L, "USD", "old"));
    FakeProvider provider = new FakeProvider();

    SyncResult result = service(provider).sync(ADMIN);

    assertThat(provider.requests).contains("AAPL 2026-03-06..2026-03-10").noneMatch(request -> request.startsWith("PRIV"));
    assertThat(result.instrumentsSynced()).isEqualTo(1);
    assertThat(result.prices().created()).isEqualTo(1);
    assertThat(result.errors()).singleElement().asString().startsWith("BRKN");
    assertThat(result.fxRates().created()).isEqualTo(Currency.values().length - 1);
    assertThat(fxService.getRate(Currency.USD, Currency.EUR, TODAY)).isPresent();
  }

  private MarketDataSyncService service(MarketDataProvider provider) {
    Clock clock = Clock.fixed(TODAY.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    return new MarketDataSyncService(provider, instruments, prices, priceService, fxService, clock);
  }

  private static final class FakeProvider implements MarketDataProvider {
    private final List<String> requests = new ArrayList<>();

    @Override public String name() { return "fake"; }
    @Override public boolean isEnabled() { return true; }

    @Override
    public List<PriceQuote> fetchDailyPrices(Instrument instrument, LocalDate from, LocalDate to) {
      String ticker = instrument.getTicker().orElseThrow();
      requests.add(ticker + " " + from + ".." + to);
      if (ticker.equals("BRKN")) {
        throw new IllegalStateException("provider error");
      }
      return List.of(PriceQuote.ofClose(to, new BigDecimal("11")));
    }

    @Override
    public Map<LocalDate, BigDecimal> fetchFxRates(Currency base, Currency quote, LocalDate from, LocalDate to) {
      return Map.of(to, new BigDecimal("1.5"));
    }
  }
}
