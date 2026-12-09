package io.github.brckjr.ppmp.persistence.repository;

import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.domain.model.fx.FxRate;
import io.github.brckjr.ppmp.domain.repository.FxRateRepository;
import io.github.brckjr.ppmp.persistence.entity.FxRateEntity;
import io.github.brckjr.ppmp.persistence.mapper.FxRateMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

@ApplicationScoped
public class FxRateRepositoryImpl extends BaseRepositoryImpl<FxRate, FxRateEntity> implements FxRateRepository {

  @Inject
  public FxRateRepositoryImpl(FxRateMapper mapper) {
    super(mapper, FxRateEntity.class);
  }

  @Override
  public List<FxRate> findByPair(Currency base, Currency quote, LocalDate from, LocalDate to) {
    return jpaStreamer.stream(FxRateEntity.class)
      .filter(entity -> entity.getBaseCurrency() == base && entity.getQuoteCurrency() == quote)
      .filter(entity -> from == null || !entity.getRateDate().isBefore(from))
      .filter(entity -> to == null || !entity.getRateDate().isAfter(to))
      .sorted(Comparator.comparing(FxRateEntity::getRateDate))
      .map(mapper::toModel)
      .toList();
  }
}
