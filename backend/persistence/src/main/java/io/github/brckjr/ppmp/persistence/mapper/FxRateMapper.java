package io.github.brckjr.ppmp.persistence.mapper;

import io.github.brckjr.ppmp.domain.model.fx.FxRate;
import io.github.brckjr.ppmp.persistence.entity.FxRateEntity;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "cdi")
public interface FxRateMapper extends BaseMapper<FxRate, FxRateEntity> {

  @Override
  default FxRate toModel(FxRateEntity entity) {
    if (entity == null) {
      return null;
    }
    return FxRate.reconstitute(
      entity.getId(),
      entity.getCreatedAt(),
      entity.getUpdatedAt(),
      entity.getBaseCurrency(),
      entity.getQuoteCurrency(),
      entity.getRateDate(),
      entity.getRate(),
      entity.getSource()
    );
  }

  @Override
  default FxRateEntity toEntity(FxRate model) {
    if (model == null) {
      return null;
    }
    FxRateEntity entity = new FxRateEntity();
    entity.setId(model.getId());
    entity.setCreatedAt(model.getCreatedAt());
    entity.setUpdatedAt(model.getUpdatedAt());
    entity.setBaseCurrency(model.getBaseCurrency());
    entity.setQuoteCurrency(model.getQuoteCurrency());
    entity.setRateDate(model.getRateDate());
    entity.setRate(model.getRate());
    entity.setSource(model.getSource().orElse(null));
    return entity;
  }

  @Override
  default void updateEntityFromModel(FxRate model, @MappingTarget FxRateEntity entity) {
    if (model == null || entity == null) {
      return;
    }
    entity.setUpdatedAt(model.getUpdatedAt());
    entity.setBaseCurrency(model.getBaseCurrency());
    entity.setQuoteCurrency(model.getQuoteCurrency());
    entity.setRateDate(model.getRateDate());
    entity.setRate(model.getRate());
    entity.setSource(model.getSource().orElse(null));
  }
}
