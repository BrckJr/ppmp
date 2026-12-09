package io.github.brckjr.ppmp.domain.service.instrument;

import io.github.brckjr.ppmp.domain.model.instrument.Instrument;
import io.github.brckjr.ppmp.domain.model.instrument.InstrumentPrice;
import io.github.brckjr.ppmp.domain.model.marketdata.ImportResult;
import io.github.brckjr.ppmp.domain.model.marketdata.PriceQuote;
import io.github.brckjr.ppmp.domain.model.shared.Actor;
import io.github.brckjr.ppmp.domain.repository.InstrumentPriceRepository;
import io.github.brckjr.ppmp.domain.repository.InstrumentRepository;
import io.github.brckjr.ppmp.domain.service.auth.AccessDeniedException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Prices follow the visibility of their instrument: readable by everyone who can see the instrument, writable only by
 * whoever maintains it (admins for global instruments, the owner for private ones). Prices are always stored in the
 * instrument's currency.
 */
@ApplicationScoped
public class InstrumentPriceService {

  static final int MAX_IMPORT_ROWS = 20_000;
  static final String MANUAL_SOURCE = "manual";

  private final InstrumentPriceRepository priceRepository;
  private final InstrumentRepository instrumentRepository;

  @Inject
  public InstrumentPriceService(InstrumentPriceRepository priceRepository, InstrumentRepository instrumentRepository) {
    this.priceRepository = priceRepository;
    this.instrumentRepository = instrumentRepository;
  }

  /** Returns empty if the instrument is unknown or not visible, otherwise its prices (oldest first). */
  public Optional<List<InstrumentPrice>> getPrices(UUID userId, UUID instrumentId, LocalDate from, LocalDate to) {
    Objects.requireNonNull(userId, "User id cannot be null");
    Objects.requireNonNull(instrumentId, "Instrument id cannot be null");
    if (from != null && to != null && from.isAfter(to)) {
      throw new IllegalArgumentException("'from' must not be after 'to'");
    }
    if (findVisible(userId, instrumentId).isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(priceRepository.findByInstrumentId(instrumentId, from, to));
  }

  public Optional<InstrumentPrice> getLatestPrice(UUID userId, UUID instrumentId) {
    Objects.requireNonNull(userId, "User id cannot be null");
    Objects.requireNonNull(instrumentId, "Instrument id cannot be null");
    return findVisible(userId, instrumentId).flatMap(instrument -> priceRepository.findLatestByInstrumentId(instrumentId));
  }

  /**
   * Stores the quotes for one instrument; an existing price for the same day is replaced. All rows are validated
   * before anything is written.
   *
   * @throws NoSuchElementException if the instrument is unknown or not visible to the actor
   * @throws AccessDeniedException  if the actor may not maintain the instrument's prices
   */
  public ImportResult importPrices(Actor actor, UUID instrumentId, List<PriceQuote> quotes, String source) {
    Objects.requireNonNull(actor, "Actor cannot be null");
    Objects.requireNonNull(instrumentId, "Instrument id cannot be null");
    Objects.requireNonNull(quotes, "Quotes cannot be null");
    Instrument instrument = findVisible(actor.userId(), instrumentId)
      .orElseThrow(() -> new NoSuchElementException("Instrument not found: " + instrumentId));
    if (!instrument.isMaintainableBy(actor)) {
      throw new AccessDeniedException("Only administrators can change prices of shared instruments");
    }
    if (quotes.size() > MAX_IMPORT_ROWS) {
      throw new IllegalArgumentException("At most " + MAX_IMPORT_ROWS + " prices can be imported at once");
    }
    String normalizedSource = source == null || source.isBlank() ? MANUAL_SOURCE : source.trim();
    if (normalizedSource.length() > 50) {
      throw new IllegalArgumentException("Price source cannot exceed 50 characters");
    }
    Set<LocalDate> dates = new HashSet<>();
    for (PriceQuote quote : quotes) {
      Objects.requireNonNull(quote, "Quote cannot be null");
      if (!dates.add(quote.date())) {
        throw new IllegalArgumentException("Duplicate price for " + quote.date());
      }
    }

    Map<LocalDate, InstrumentPrice> existing = priceRepository.findByInstrumentId(instrumentId, null, null).stream()
      .collect(Collectors.toMap(InstrumentPrice::getPriceDate, Function.identity(), (first, ignored) -> first));
    int created = 0;
    int updated = 0;
    for (PriceQuote quote : quotes) {
      InstrumentPrice price = InstrumentPrice.create(
        instrument,
        quote.date(),
        quote.open(),
        quote.high(),
        quote.low(),
        quote.close(),
        quote.adjClose(),
        quote.volume(),
        instrument.getCurrency(),
        normalizedSource
      );
      InstrumentPrice stored = existing.get(quote.date());
      if (stored == null) {
        priceRepository.persist(price);
        created++;
      } else {
        priceRepository.update(stored.getId(), price);
        updated++;
      }
    }
    return new ImportResult(created, updated);
  }

  private Optional<Instrument> findVisible(UUID userId, UUID instrumentId) {
    return instrumentRepository.findById(instrumentId).filter(instrument -> instrument.isVisibleTo(userId));
  }
}
