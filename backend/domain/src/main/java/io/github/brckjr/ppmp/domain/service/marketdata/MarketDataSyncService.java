package io.github.brckjr.ppmp.domain.service.marketdata;

import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.domain.model.fx.FxRate;
import io.github.brckjr.ppmp.domain.model.instrument.Instrument;
import io.github.brckjr.ppmp.domain.model.instrument.InstrumentPrice;
import io.github.brckjr.ppmp.domain.model.marketdata.ImportResult;
import io.github.brckjr.ppmp.domain.model.marketdata.PriceQuote;
import io.github.brckjr.ppmp.domain.model.marketdata.SyncResult;
import io.github.brckjr.ppmp.domain.model.shared.Actor;
import io.github.brckjr.ppmp.domain.repository.InstrumentPriceRepository;
import io.github.brckjr.ppmp.domain.repository.InstrumentRepository;
import io.github.brckjr.ppmp.domain.service.auth.AccessDeniedException;
import io.github.brckjr.ppmp.domain.service.fx.FxService;
import io.github.brckjr.ppmp.domain.service.instrument.InstrumentPriceService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pulls missing daily prices of all global instruments and the EUR FX rates from the configured
 * {@link MarketDataProvider}. Private instruments are never synced (their owners maintain them).
 */
@ApplicationScoped
public class MarketDataSyncService {

  /** How far back the first sync of an instrument / currency pair reaches. */
  static final int INITIAL_HISTORY_YEARS = 5;
  static final Currency FX_BASE = Currency.EUR;

  private final MarketDataProvider provider;
  private final InstrumentRepository instrumentRepository;
  private final InstrumentPriceRepository priceRepository;
  private final InstrumentPriceService priceService;
  private final FxService fxService;
  private final Clock clock;

  @Inject
  public MarketDataSyncService(
    MarketDataProvider provider,
    InstrumentRepository instrumentRepository,
    InstrumentPriceRepository priceRepository,
    InstrumentPriceService priceService,
    FxService fxService
  ) {
    this(provider, instrumentRepository, priceRepository, priceService, fxService, Clock.systemUTC());
  }

  MarketDataSyncService(
    MarketDataProvider provider,
    InstrumentRepository instrumentRepository,
    InstrumentPriceRepository priceRepository,
    InstrumentPriceService priceService,
    FxService fxService,
    Clock clock
  ) {
    this.provider = provider;
    this.instrumentRepository = instrumentRepository;
    this.priceRepository = priceRepository;
    this.priceService = priceService;
    this.fxService = fxService;
    this.clock = clock;
  }

  public SyncResult sync(Actor actor) {
    Objects.requireNonNull(actor, "Actor cannot be null");
    if (!actor.isAdmin()) {
      throw new AccessDeniedException("Only administrators can run the market data sync");
    }
    if (!provider.isEnabled()) {
      return new SyncResult(provider.name(), false, 0, ImportResult.EMPTY, ImportResult.EMPTY,
        List.of("No market data provider is configured; use the manual / CSV import instead"));
    }

    LocalDate today = LocalDate.now(clock);
    List<String> errors = new ArrayList<>();
    ImportResult prices = ImportResult.EMPTY;
    int synced = 0;
    for (Instrument instrument : instrumentRepository.findGlobal()) {
      LocalDate from = priceRepository.findLatestByInstrumentId(instrument.getId())
        .map(InstrumentPrice::getPriceDate)
        .map(date -> date.plusDays(1))
        .orElse(today.minusYears(INITIAL_HISTORY_YEARS));
      if (from.isAfter(today)) {
        continue;
      }
      try {
        List<PriceQuote> quotes = provider.fetchDailyPrices(instrument, from, today);
        if (!quotes.isEmpty()) {
          prices = prices.plus(priceService.importPrices(actor, instrument.getId(), quotes, provider.name()));
        }
        synced++;
      } catch (RuntimeException ex) {
        errors.add(instrument.getTicker().orElse(instrument.getId().toString()) + ": " + ex.getMessage());
      }
    }

    ImportResult fxRates = ImportResult.EMPTY;
    for (Currency quote : Currency.values()) {
      if (quote == FX_BASE) {
        continue;
      }
      LocalDate from = fxService.getRates(FX_BASE, quote, null, null).stream()
        .map(FxRate::getRateDate)
        .max(LocalDate::compareTo)
        .map(date -> date.plusDays(1))
        .orElse(today.minusYears(INITIAL_HISTORY_YEARS));
      if (from.isAfter(today)) {
        continue;
      }
      try {
        List<FxRate> rates = provider.fetchFxRates(FX_BASE, quote, from, today).entrySet().stream()
          .map(entry -> FxRate.create(FX_BASE, quote, entry.getKey(), entry.getValue(), provider.name()))
          .toList();
        if (!rates.isEmpty()) {
          fxRates = fxRates.plus(fxService.importRates(actor, rates));
        }
      } catch (RuntimeException ex) {
        errors.add(FX_BASE + "/" + quote + ": " + ex.getMessage());
      }
    }
    return new SyncResult(provider.name(), true, synced, prices, fxRates, errors);
  }
}
