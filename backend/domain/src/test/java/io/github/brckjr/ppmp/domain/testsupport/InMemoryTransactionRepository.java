package io.github.brckjr.ppmp.domain.testsupport;

import io.github.brckjr.ppmp.domain.model.transaction.Transaction;
import io.github.brckjr.ppmp.domain.repository.TransactionRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class InMemoryTransactionRepository extends InMemoryRepository<Transaction> implements TransactionRepository {

  @Override
  public List<Transaction> findByUserId(UUID userId) {
    return store.values().stream().filter(t -> t.getUserId().equals(userId)).toList();
  }

  @Override
  public Optional<Transaction> findByIdAndUserId(UUID id, UUID userId) {
    return findById(id).filter(t -> t.getUserId().equals(userId));
  }
}
