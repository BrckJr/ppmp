package io.github.brckjr.ppmp.domain.service.instrument;

import io.github.brckjr.ppmp.domain.model.instrument.Instrument;
import io.github.brckjr.ppmp.domain.model.shared.Actor;
import io.github.brckjr.ppmp.domain.repository.InstrumentRepository;
import io.github.brckjr.ppmp.domain.service.auth.AccessDeniedException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Instruments are either global (shared master data, maintained by admins) or private to one user. A user sees the
 * global instruments plus their own; instruments of other users are treated as non-existent.
 */
@ApplicationScoped
public class InstrumentService {

  private final InstrumentRepository repository;

  @Inject
  public InstrumentService(InstrumentRepository repository) {
    this.repository = repository;
  }

  public List<Instrument> getAllInstruments(UUID userId, String query, String type, int limit, int offset) {
    Objects.requireNonNull(userId, "User id cannot be null");
    String normalizedQuery = query == null || query.isBlank() ? null : query.trim().toLowerCase(Locale.ROOT);
    String normalizedType = type == null || type.isBlank() ? null : type.trim();

    return repository.findVisibleTo(userId).stream()
      .filter(instrument -> normalizedType == null || instrument.getType().filter(normalizedType::equalsIgnoreCase).isPresent())
      .filter(instrument -> normalizedQuery == null || matches(instrument, normalizedQuery))
      .sorted(Comparator.comparing((Instrument instrument) -> instrument.getTicker().orElse(""), String.CASE_INSENSITIVE_ORDER)
        .thenComparing(Instrument::getId))
      .skip(Math.max(offset, 0))
      .limit(Math.max(limit, 0))
      .toList();
  }

  public Optional<Instrument> getInstrumentById(UUID userId, UUID id) {
    Objects.requireNonNull(userId, "User id cannot be null");
    Objects.requireNonNull(id, "Instrument id cannot be null");
    return repository.findById(id).filter(instrument -> instrument.isVisibleTo(userId));
  }

  /** The user's private instrument with that ticker, otherwise the global one. */
  public Optional<Instrument> getInstrumentByTicker(UUID userId, String ticker) {
    Objects.requireNonNull(userId, "User id cannot be null");
    if (ticker == null || ticker.isBlank()) {
      return Optional.empty();
    }
    String normalized = ticker.trim().toUpperCase(Locale.ROOT);
    return repository.findByTicker(normalized, userId).or(() -> repository.findByTicker(normalized, null));
  }

  /**
   * Registers a new instrument. Global instruments may only be created by admins, private ones only for the actor
   * itself. Ticker and ISIN must be unique among the global instruments and among the actor's private ones; a
   * private instrument may also not duplicate a global one (the global one should be used instead).
   */
  public Instrument createInstrument(Actor actor, Instrument instrument) {
    Objects.requireNonNull(actor, "Actor cannot be null");
    Objects.requireNonNull(instrument, "Instrument cannot be null");
    if (!instrument.isMaintainableBy(actor)) {
      throw new AccessDeniedException(instrument.isGlobal()
        ? "Only administrators can create shared instruments"
        : "Instruments can only be created for yourself");
    }
    UUID owner = instrument.getOwnerUserId().orElse(null);
    instrument.getTicker().ifPresent(ticker -> {
      if (repository.findByTicker(ticker, owner).isPresent() || (owner != null && repository.findByTicker(ticker, null).isPresent())) {
        throw new IllegalArgumentException("Instrument with ticker already exists: " + ticker);
      }
    });
    instrument.getIsin().ifPresent(isin -> {
      if (repository.findByIsin(isin, owner).isPresent() || (owner != null && repository.findByIsin(isin, null).isPresent())) {
        throw new IllegalArgumentException("Instrument with ISIN already exists: " + isin);
      }
    });
    return repository.persist(instrument);
  }

  /** Updates the descriptive data of an instrument; its scope (owner) cannot change. */
  public Instrument updateInstrument(Actor actor, UUID id, Instrument instrument) {
    Objects.requireNonNull(actor, "Actor cannot be null");
    Objects.requireNonNull(id, "Instrument id cannot be null");
    Objects.requireNonNull(instrument, "Instrument cannot be null");
    Instrument existing = repository.findById(id)
      .filter(candidate -> candidate.isVisibleTo(actor.userId()))
      .orElseThrow(() -> new java.util.NoSuchElementException("Instrument not found: " + id));
    if (!existing.isMaintainableBy(actor)) {
      throw new AccessDeniedException("Only administrators can change shared instruments");
    }
    return repository.update(id, instrument);
  }

  private static boolean matches(Instrument instrument, String query) {
    return instrument.getTicker().filter(value -> value.toLowerCase(Locale.ROOT).contains(query)).isPresent()
      || instrument.getName().filter(value -> value.toLowerCase(Locale.ROOT).contains(query)).isPresent()
      || instrument.getIsin().filter(value -> value.toLowerCase(Locale.ROOT).contains(query)).isPresent();
  }
}
