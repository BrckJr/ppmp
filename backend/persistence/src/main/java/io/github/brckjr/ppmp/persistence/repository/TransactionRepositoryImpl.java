package io.github.brckjr.ppmp.persistence.repository;

import io.github.brckjr.ppmp.domain.model.transaction.Transaction;
import io.github.brckjr.ppmp.domain.repository.TransactionRepository;
import io.github.brckjr.ppmp.persistence.entity.InstrumentEntity;
import io.github.brckjr.ppmp.persistence.entity.TransactionEntity;
import io.github.brckjr.ppmp.persistence.mapper.TransactionMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class TransactionRepositoryImpl extends BaseRepositoryImpl<Transaction, TransactionEntity> implements TransactionRepository {

  @Inject
  public TransactionRepositoryImpl(TransactionMapper mapper) {
    super(mapper, TransactionEntity.class);
  }

  @Override
  public List<Transaction> findByUserId(UUID userId) {
    return where("e.userId = :userId", Map.of("userId", userId));
  }

  @Override
  public Optional<Transaction> findByIdAndUserId(UUID id, UUID userId) {
    return firstWhere("e.id = :id AND e.userId = :userId", Map.of("id", id, "userId", userId), null);
  }

  @Override
  protected void resolveReferences(TransactionEntity entity) {
    InstrumentEntity instrument = entity.getInstrument();
    if (instrument != null) {
      entity.setInstrument(entityManager.getReference(InstrumentEntity.class, instrument.getId()));
    }
  }
}
