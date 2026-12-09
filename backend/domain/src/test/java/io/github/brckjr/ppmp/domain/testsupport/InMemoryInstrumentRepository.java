package io.github.brckjr.ppmp.domain.testsupport;

import io.github.brckjr.ppmp.domain.model.instrument.Instrument;
import io.github.brckjr.ppmp.domain.repository.InstrumentRepository;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public class InMemoryInstrumentRepository extends InMemoryRepository<Instrument> implements InstrumentRepository {

  @Override
  public Optional<Instrument> findByTicker(String ticker, UUID ownerUserId) {
    return store.values().stream()
      .filter(instrument -> Objects.equals(instrument.getOwnerUserId().orElse(null), ownerUserId))
      .filter(instrument -> instrument.getTicker().filter(ticker::equalsIgnoreCase).isPresent())
      .findFirst();
  }

  @Override
  public Optional<Instrument> findByIsin(String isin, UUID ownerUserId) {
    return store.values().stream()
      .filter(instrument -> Objects.equals(instrument.getOwnerUserId().orElse(null), ownerUserId))
      .filter(instrument -> instrument.getIsin().filter(isin::equalsIgnoreCase).isPresent())
      .findFirst();
  }

  @Override
  public List<Instrument> findVisibleTo(UUID userId) {
    return store.values().stream().filter(instrument -> instrument.isVisibleTo(userId)).toList();
  }

  @Override
  public List<Instrument> findGlobal() {
    return store.values().stream().filter(Instrument::isGlobal).toList();
  }
}
