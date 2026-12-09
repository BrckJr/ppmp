package io.github.brckjr.ppmp.domain.testsupport;

import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.domain.model.fx.FxRate;
import io.github.brckjr.ppmp.domain.repository.FxRateRepository;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

public class InMemoryFxRateRepository extends InMemoryRepository<FxRate> implements FxRateRepository {

  @Override
  public List<FxRate> findByPair(Currency base, Currency quote, LocalDate from, LocalDate to) {
    return store.values().stream()
      .filter(rate -> rate.getBaseCurrency() == base && rate.getQuoteCurrency() == quote)
      .filter(rate -> from == null || !rate.getRateDate().isBefore(from))
      .filter(rate -> to == null || !rate.getRateDate().isAfter(to))
      .sorted(Comparator.comparing(FxRate::getRateDate))
      .toList();
  }
}
