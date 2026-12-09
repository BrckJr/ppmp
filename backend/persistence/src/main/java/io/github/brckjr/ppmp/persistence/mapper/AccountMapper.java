package io.github.brckjr.ppmp.persistence.mapper;

import io.github.brckjr.ppmp.domain.model.account.Account;
import io.github.brckjr.ppmp.persistence.entity.AccountEntity;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "cdi")
public interface AccountMapper extends BaseMapper<Account, AccountEntity> {

  @Override
  default Account toModel(AccountEntity entity) {
    if (entity == null) {
      return null;
    }
    return Account.reconstitute(
      entity.getId(),
      entity.getCreatedAt(),
      entity.getUpdatedAt(),
      entity.getUserId(),
      entity.getName(),
      entity.getType(),
      entity.getInstitution(),
      entity.getCurrency(),
      entity.isArchived()
    );
  }

  @Override
  default AccountEntity toEntity(Account model) {
    if (model == null) {
      return null;
    }
    AccountEntity entity = new AccountEntity();
    entity.setId(model.getId());
    entity.setCreatedAt(model.getCreatedAt());
    entity.setUpdatedAt(model.getUpdatedAt());
    entity.setUserId(model.getUserId());
    entity.setName(model.getName());
    entity.setType(model.getType());
    entity.setInstitution(model.getInstitution().orElse(null));
    entity.setCurrency(model.getCurrency());
    entity.setArchived(model.isArchived());
    return entity;
  }

  /** Owner and currency are immutable and therefore not copied. */
  @Override
  default void updateEntityFromModel(Account model, @MappingTarget AccountEntity entity) {
    if (model == null || entity == null) {
      return;
    }
    entity.setUpdatedAt(model.getUpdatedAt());
    entity.setName(model.getName());
    entity.setType(model.getType());
    entity.setInstitution(model.getInstitution().orElse(null));
    entity.setArchived(model.isArchived());
  }
}
