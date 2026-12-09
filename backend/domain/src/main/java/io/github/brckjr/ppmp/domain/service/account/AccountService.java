package io.github.brckjr.ppmp.domain.service.account;

import io.github.brckjr.ppmp.common.enums.AccountType;
import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.domain.model.account.Account;
import io.github.brckjr.ppmp.domain.repository.AccountRepository;
import io.github.brckjr.ppmp.domain.repository.TransactionRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.UUID;

/** Accounts are strictly per user: accounts of other users are treated as non-existent. */
@ApplicationScoped
public class AccountService {

  private final AccountRepository repository;
  private final TransactionRepository transactionRepository;

  @Inject
  public AccountService(AccountRepository repository, TransactionRepository transactionRepository) {
    this.repository = repository;
    this.transactionRepository = transactionRepository;
  }

  public List<Account> getAccounts(UUID userId) {
    Objects.requireNonNull(userId, "User id cannot be null");
    return repository.findByUserId(userId).stream()
      .sorted(Comparator.comparing(Account::isArchived)
        .thenComparing(account -> account.getName().toLowerCase(Locale.ROOT))
        .thenComparing(Account::getId))
      .toList();
  }

  public Account getAccount(UUID userId, UUID accountId) {
    Objects.requireNonNull(userId, "User id cannot be null");
    Objects.requireNonNull(accountId, "Account id cannot be null");
    return repository.findByIdAndUserId(accountId, userId)
      .orElseThrow(() -> new NoSuchElementException("Account not found: " + accountId));
  }

  /** Account names are unique per user (case-insensitive). */
  public Account createAccount(UUID userId, String name, AccountType type, String institution, Currency currency) {
    Account account = Account.create(userId, name, type, institution, currency);
    requireUniqueName(userId, account.getName(), null);
    return repository.persist(account);
  }

  public Account updateAccount(UUID userId, UUID accountId, String name, AccountType type, String institution, boolean archived) {
    Account account = getAccount(userId, accountId);
    // Check before mutating, so a rejected rename leaves the account untouched
    requireUniqueName(userId, name == null ? null : name.trim(), accountId);
    account.update(name, type, institution, archived);
    return repository.update(accountId, account);
  }

  /** Accounts with transactions cannot be deleted (that would lose history); archive them instead. */
  public void deleteAccount(UUID userId, UUID accountId) {
    Account account = getAccount(userId, accountId);
    boolean hasTransactions = transactionRepository.findByUserId(userId).stream()
      .anyMatch(transaction -> transaction.getAccountId().filter(account.getId()::equals).isPresent());
    if (hasTransactions) {
      throw new IllegalStateException("The account still has transactions; archive it instead");
    }
    repository.deleteById(account.getId());
  }

  private void requireUniqueName(UUID userId, String name, UUID ignoredAccountId) {
    boolean taken = repository.findByUserId(userId).stream()
      .filter(existing -> !existing.getId().equals(ignoredAccountId))
      .anyMatch(existing -> existing.getName().equalsIgnoreCase(name));
    if (taken) {
      throw new IllegalArgumentException("An account with this name already exists");
    }
  }
}
