package io.github.brckjr.ppmp.domain.repository;

import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.domain.model.fx.FxRate;

import java.time.LocalDate;
import java.util.List;

public interface FxRateRepository extends BaseRepository<FxRate> {

  /** Rates of one direction (base → quote) within the inclusive date range (null bounds are open), oldest first. */
  List<FxRate> findByPair(Currency base, Currency quote, LocalDate from, LocalDate to);
}
