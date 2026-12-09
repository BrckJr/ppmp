package io.github.brckjr.ppmp.domain.testsupport;

import io.github.brckjr.ppmp.domain.model.account.Account;
import io.github.brckjr.ppmp.domain.repository.AccountRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class InMemoryAccountRepository extends InMemoryRepository<Account> implements AccountRepository {

  @Override
  public List<Account> findByUserId(UUID userId) {
    return store.values().stream().filter(a -> a.isOwnedBy(userId)).toList();
  }

  @Override
  public Optional<Account> findByIdAndUserId(UUID id, UUID userId) {
    return findById(id).filter(a -> a.isOwnedBy(userId));
  }
}
