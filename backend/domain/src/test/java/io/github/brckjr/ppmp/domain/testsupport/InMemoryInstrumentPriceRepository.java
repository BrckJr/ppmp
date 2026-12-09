package io.github.brckjr.ppmp.domain.testsupport;

import io.github.brckjr.ppmp.domain.model.instrument.InstrumentPrice;
import io.github.brckjr.ppmp.domain.repository.InstrumentPriceRepository;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class InMemoryInstrumentPriceRepository extends InMemoryRepository<InstrumentPrice> implements InstrumentPriceRepository {

  @Override
  public List<InstrumentPrice> findByInstrumentId(UUID instrumentId, LocalDate from, LocalDate to) {
    return store.values().stream()
      .filter(price -> price.getInstrument().getId().equals(instrumentId))
      .filter(price -> from == null || !price.getPriceDate().isBefore(from))
      .filter(price -> to == null || !price.getPriceDate().isAfter(to))
      .sorted(Comparator.comparing(InstrumentPrice::getPriceDate))
      .toList();
  }

  @Override
  public Optional<InstrumentPrice> findLatestByInstrumentId(UUID instrumentId) {
    return findByInstrumentId(instrumentId, null, null).stream().max(Comparator.comparing(InstrumentPrice::getPriceDate));
  }

  @Override
  public Optional<InstrumentPrice> findByInstrumentIdAndDate(UUID instrumentId, LocalDate priceDate) {
    return findByInstrumentId(instrumentId, priceDate, priceDate).stream().findFirst();
  }
}
