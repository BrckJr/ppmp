package io.github.brckjr.ppmp.domain.repository;

import io.github.brckjr.ppmp.domain.model.account.Account;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccountRepository extends BaseRepository<Account> {

  List<Account> findByUserId(UUID userId);

  /** Only returns the account if it belongs to the given user. */
  Optional<Account> findByIdAndUserId(UUID id, UUID userId);
}
