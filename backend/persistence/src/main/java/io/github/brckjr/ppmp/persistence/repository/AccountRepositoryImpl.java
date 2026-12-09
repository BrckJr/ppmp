package io.github.brckjr.ppmp.persistence.repository;

import io.github.brckjr.ppmp.domain.model.account.Account;
import io.github.brckjr.ppmp.domain.repository.AccountRepository;
import io.github.brckjr.ppmp.persistence.entity.AccountEntity;
import io.github.brckjr.ppmp.persistence.mapper.AccountMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class AccountRepositoryImpl extends BaseRepositoryImpl<Account, AccountEntity> implements AccountRepository {

  @Inject
  public AccountRepositoryImpl(AccountMapper mapper) {
    super(mapper, AccountEntity.class);
  }

  @Override
  public List<Account> findByUserId(UUID userId) {
    return where("e.userId = :userId", Map.of("userId", userId));
  }

  @Override
  public Optional<Account> findByIdAndUserId(UUID id, UUID userId) {
    return firstWhere("e.id = :id AND e.userId = :userId", Map.of("id", id, "userId", userId), null);
  }
}
