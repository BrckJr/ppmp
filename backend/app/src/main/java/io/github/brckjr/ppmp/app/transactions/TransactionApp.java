package io.github.brckjr.ppmp.app.transactions;

import io.github.brckjr.ppmp.api.transactions.TransactionApi;
import io.github.brckjr.ppmp.api.transactions.dto.TransactionDto;
import io.github.brckjr.ppmp.api.transactions.dto.TransactionMetricsDto;
import io.github.brckjr.ppmp.app.auth.CurrentUser;
import io.github.brckjr.ppmp.app.transactions.mapper.TransactionDtoMapper;
import io.github.brckjr.ppmp.app.transactions.mapper.TransactionMetricsDtoMapper;
import io.github.brckjr.ppmp.common.enums.TransactionType;
import io.github.brckjr.ppmp.domain.model.account.Account;
import io.github.brckjr.ppmp.domain.service.account.AccountService;
import io.github.brckjr.ppmp.domain.service.transactions.TransactionService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.NotFoundException;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@ApplicationScoped
public class TransactionApp implements TransactionApi {

  private final TransactionService service;
  private final AccountService accountService;
  private final TransactionDtoMapper transactionDtoMapper;
  private final TransactionMetricsDtoMapper transactionMetricsDtoMapper;
  private final CurrentUser currentUser;

  @Inject
  public TransactionApp(
    TransactionService service,
    AccountService accountService,
    TransactionDtoMapper transactionDtoMapper,
    TransactionMetricsDtoMapper transactionMetricsDtoMapper,
    CurrentUser currentUser
  ) {
    this.service = service;
    this.accountService = accountService;
    this.transactionDtoMapper = transactionDtoMapper;
    this.transactionMetricsDtoMapper = transactionMetricsDtoMapper;
    this.currentUser = currentUser;
  }

  private Map<UUID, String> accountNames(UUID userId) {
    return accountService.getAccounts(userId).stream().collect(Collectors.toMap(Account::getId, Account::getName));
  }

  @Override
  public List<TransactionDto> getAllTransactions(TransactionType type, UUID accountId, int limit, int offset) {
    UUID userId = currentUser.id();
    Map<UUID, String> accountNames = accountNames(userId);
    return service.getAllTransactions(userId, type, accountId, limit, offset).stream()
      .map(transaction -> transactionDtoMapper.toDto(transaction, accountNames))
      .toList();
  }

  @Override
  public TransactionDto getTransactionById(UUID id) {
    UUID userId = currentUser.id();
    return service.getTransactionById(userId, id)
      .map(transaction -> transactionDtoMapper.toDto(transaction, accountNames(userId)))
      .orElseThrow(() -> new NotFoundException("Transaction not found: " + id));
  }

  @Override
  public TransactionDto createTransaction(TransactionDto newTransaction) {
    try {
      UUID userId = currentUser.id();
      return transactionDtoMapper.toDto(service.createTransaction(userId, transactionDtoMapper.toCommand(newTransaction)), accountNames(userId));
    } catch (IllegalArgumentException | NullPointerException ex) {
      throw new BadRequestException(ex.getMessage(), ex);
    }
  }

  @Override
  public void deleteTransaction(UUID id) {
    if (!service.deleteTransaction(currentUser.id(), id)) {
      throw new NotFoundException("Transaction not found: " + id);
    }
  }

  @Override
  public TransactionMetricsDto getTransactionMetrics(String period) {
    try {
      return transactionMetricsDtoMapper.toDto(service.getTransactionMetrics(currentUser.id(), period));

    } catch (IllegalArgumentException ex) {
      throw new BadRequestException(ex.getMessage(), ex);
    }
  }

}
