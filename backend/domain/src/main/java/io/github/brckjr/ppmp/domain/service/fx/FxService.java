package io.github.brckjr.ppmp.domain.service.fx;

import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.domain.model.fx.FxRate;
import io.github.brckjr.ppmp.domain.model.marketdata.ImportResult;
import io.github.brckjr.ppmp.domain.model.shared.Actor;
import io.github.brckjr.ppmp.domain.repository.FxRateRepository;
import io.github.brckjr.ppmp.domain.service.auth.AccessDeniedException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** FX rates are global master data: everyone may read them, only admins (or the market data sync) may write them. */
@ApplicationScoped
public class FxService {

  static final int MAX_IMPORT_ROWS = 20_000;

  private final FxRateRepository repository;

  @Inject
  public FxService(FxRateRepository repository) {
    this.repository = repository;
  }

  /** Snapshot of all stored rates for bulk conversions (e.g. valuing a portfolio over time). */
  public FxRateTable loadTable() {
    return new FxRateTable(repository.findAll());
  }

  public Optional<BigDecimal> getRate(Currency from, Currency to, LocalDate date) {
    Objects.requireNonNull(from, "Source currency cannot be null");
    Objects.requireNonNull(to, "Target currency cannot be null");
    Objects.requireNonNull(date, "Date cannot be null");
    return from == to ? Optional.of(BigDecimal.ONE) : loadTable().rate(from, to, date);
  }

  public List<FxRate> getRates(Currency base, Currency quote, LocalDate from, LocalDate to) {
    Objects.requireNonNull(base, "Base currency cannot be null");
    Objects.requireNonNull(quote, "Quote currency cannot be null");
    if (from != null && to != null && from.isAfter(to)) {
      throw new IllegalArgumentException("'from' must not be after 'to'");
    }
    return repository.findByPair(base, quote, from, to);
  }

  /** The most recent stored rate of every pair. */
  public List<FxRate> getLatestRates() {
    return repository.findAll().stream()
      .collect(Collectors.toMap(
        rate -> rate.getBaseCurrency().name() + "/" + rate.getQuoteCurrency().name(),
        rate -> rate,
        (first, second) -> first.getRateDate().isAfter(second.getRateDate()) ? first : second))
      .values().stream()
      .sorted(Comparator.comparing((FxRate rate) -> rate.getBaseCurrency().name()).thenComparing(rate -> rate.getQuoteCurrency().name()))
      .toList();
  }

  /** Stores the rates; an existing rate for the same pair and day is replaced. Validates all rows before writing. */
  public ImportResult importRates(Actor actor, List<FxRate> rates) {
    Objects.requireNonNull(actor, "Actor cannot be null");
    Objects.requireNonNull(rates, "Rates cannot be null");
    if (!actor.isAdmin()) {
      throw new AccessDeniedException("Only administrators can import FX rates");
    }
    if (rates.size() > MAX_IMPORT_ROWS) {
      throw new IllegalArgumentException("At most " + MAX_IMPORT_ROWS + " FX rates can be imported at once");
    }
    Set<String> keys = new HashSet<>();
    for (FxRate rate : rates) {
      if (!keys.add(key(rate))) {
        throw new IllegalArgumentException("Duplicate FX rate for " + rate.getBaseCurrency() + "/" + rate.getQuoteCurrency() + " on " + rate.getRateDate());
      }
    }

    Map<String, FxRate> existing = new HashMap<>();
    rates.stream()
      .map(rate -> List.of(rate.getBaseCurrency(), rate.getQuoteCurrency()))
      .distinct()
      .forEach(pair -> repository.findByPair(pair.get(0), pair.get(1), null, null)
        .forEach(stored -> existing.put(key(stored), stored)));

    int created = 0;
    int updated = 0;
    for (FxRate rate : rates) {
      FxRate stored = existing.get(key(rate));
      if (stored == null) {
        repository.persist(rate);
        created++;
      } else {
        repository.update(stored.getId(), rate);
        updated++;
      }
    }
    return new ImportResult(created, updated);
  }

  private static String key(FxRate rate) {
    return rate.getBaseCurrency().name() + "/" + rate.getQuoteCurrency().name() + "/" + rate.getRateDate();
  }
}
