package io.github.brckjr.ppmp.app.transactions.mapper;

import io.github.brckjr.ppmp.api.transactions.dto.TransactionDto;
import io.github.brckjr.ppmp.domain.model.instrument.Instrument;
import io.github.brckjr.ppmp.domain.model.transaction.Transaction;
import io.github.brckjr.ppmp.domain.service.transactions.NewTransaction;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

import java.util.Map;
import java.util.UUID;

@Mapper(componentModel = "cdi", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface TransactionDtoMapper {

  default TransactionDto toDto(Transaction domain) {
    return toDto(domain, Map.of());
  }

  /** {@code accountNames} resolves the account id to its display name (accounts of the same user only). */
  default TransactionDto toDto(Transaction domain, Map<UUID, String> accountNames) {
    UUID accountId = domain.getAccountId().orElse(null);
    return new TransactionDto(
      domain.getId(),
      domain.getTimestamp(),
      domain.getTransactionType(),
      domain.getInstrument().map(Instrument::getId).orElse(null),
      domain.getTicker(),
      domain.getInstrument().flatMap(Instrument::getName).orElse(null),
      domain.getQuantity().orElse(null),
      domain.getUnitPrice().orElse(null),
      domain.getGrossAmount(),
      domain.getCurrency(),
      domain.getComment().orElse(null),
      accountId,
      accountId == null ? null : accountNames.get(accountId),
      domain.getFee(),
      domain.getTax()
    );
  }

  default NewTransaction toCommand(TransactionDto dto) {
    return new NewTransaction(
      dto.timestamp(),
      dto.type(),
      dto.instrumentId(),
      dto.ticker(),
      dto.unitPrice(),
      dto.quantity(),
      dto.grossAmount(),
      dto.currency(),
      dto.comment(),
      dto.accountId(),
      dto.fee(),
      dto.tax()
    );
  }
}
