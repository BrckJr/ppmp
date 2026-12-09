package io.github.brckjr.ppmp.domain.repository;


import io.github.brckjr.ppmp.domain.model.instrument.Instrument;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InstrumentRepository extends BaseRepository<Instrument> {

  /** Exact scope match: {@code ownerUserId == null} searches global instruments, otherwise that user's private ones. */
  Optional<Instrument> findByTicker(String ticker, UUID ownerUserId);

  /** Exact scope match, see {@link #findByTicker(String, UUID)}. */
  Optional<Instrument> findByIsin(String isin, UUID ownerUserId);

  /** Global instruments plus the private instruments of the given user. */
  List<Instrument> findVisibleTo(UUID userId);

  /** Global instruments only. */
  List<Instrument> findGlobal();
}
