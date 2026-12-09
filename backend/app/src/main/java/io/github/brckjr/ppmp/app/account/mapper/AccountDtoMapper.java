package io.github.brckjr.ppmp.app.account.mapper;

import io.github.brckjr.ppmp.api.account.dto.AccountDto;
import io.github.brckjr.ppmp.domain.model.account.Account;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "cdi", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface AccountDtoMapper {

  default AccountDto toDto(Account domain) {
    return new AccountDto(
      domain.getId(),
      domain.getName(),
      domain.getType(),
      domain.getInstitution().orElse(null),
      domain.getCurrency(),
      domain.isArchived()
    );
  }
}
