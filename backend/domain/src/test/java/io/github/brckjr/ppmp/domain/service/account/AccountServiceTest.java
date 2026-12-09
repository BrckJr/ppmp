package io.github.brckjr.ppmp.domain.service.account;

import io.github.brckjr.ppmp.common.enums.AccountType;
import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.common.enums.TransactionType;
import io.github.brckjr.ppmp.domain.model.account.Account;
import io.github.brckjr.ppmp.domain.model.transaction.Transaction;
import io.github.brckjr.ppmp.domain.testsupport.InMemoryAccountRepository;
import io.github.brckjr.ppmp.domain.testsupport.InMemoryTransactionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.NoSuchElementException;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccountServiceTest {

  private static final UUID USER = UUID.randomUUID();
  private static final UUID OTHER_USER = UUID.randomUUID();

  private final InMemoryAccountRepository accounts = new InMemoryAccountRepository();
  private final InMemoryTransactionRepository transactions = new InMemoryTransactionRepository();
  private final AccountService service = new AccountService(accounts, transactions);

  @Test
  @DisplayName("Should create accounts with normalized fields and reject invalid input")
  void createAccountValidates() {
    Account created = service.createAccount(USER, "  Main broker ", AccountType.BROKERAGE, "  ", Currency.EUR);

    assertThat(created.getName()).isEqualTo("Main broker");
    assertThat(created.getInstitution()).isEmpty();
    assertThat(created.isArchived()).isFalse();
    assertThatThrownBy(() -> service.createAccount(USER, " ", AccountType.BANK, null, Currency.EUR))
      .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.createAccount(USER, "x".repeat(101), AccountType.BANK, null, Currency.EUR))
      .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.createAccount(USER, "Bank", null, null, Currency.EUR))
      .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> service.createAccount(USER, "Bank", AccountType.BANK, null, null))
      .isInstanceOf(NullPointerException.class);
  }

  @Test
  @DisplayName("Should keep account names unique per user, ignoring case")
  void accountNamesAreUniquePerUser() {
    Account first = service.createAccount(USER, "Broker", AccountType.BROKERAGE, null, Currency.EUR);
    Account second = service.createAccount(USER, "Bank", AccountType.BANK, null, Currency.EUR);

    assertThatThrownBy(() -> service.createAccount(USER, "broker", AccountType.BANK, null, Currency.EUR))
      .isInstanceOf(IllegalArgumentException.class);
    assertThat(service.createAccount(OTHER_USER, "Broker", AccountType.BROKERAGE, null, Currency.EUR)).isNotNull();
    assertThatThrownBy(() -> service.updateAccount(USER, second.getId(), "BROKER", AccountType.BANK, null, false))
      .isInstanceOf(IllegalArgumentException.class);
    assertThat(service.updateAccount(USER, first.getId(), "BROKER", AccountType.BROKERAGE, "Bank AG", false).getName())
      .isEqualTo("BROKER");
  }

  @Test
  @DisplayName("Should list own accounts only, active first and sorted by name")
  void getAccountsIsUserScopedAndSorted() {
    Account zeta = service.createAccount(USER, "zeta", AccountType.BANK, null, Currency.EUR);
    Account alpha = service.createAccount(USER, "Alpha", AccountType.BANK, null, Currency.EUR);
    Account archived = service.createAccount(USER, "Aaa", AccountType.BANK, null, Currency.EUR);
    service.updateAccount(USER, archived.getId(), "Aaa", AccountType.BANK, null, true);
    service.createAccount(OTHER_USER, "Foreign", AccountType.BANK, null, Currency.EUR);

    assertThat(service.getAccounts(USER)).extracting(Account::getId)
      .containsExactly(alpha.getId(), zeta.getId(), archived.getId());
  }

  @Test
  @DisplayName("Should treat accounts of other users as non-existent")
  void foreignAccountsAreNotFound() {
    Account foreign = service.createAccount(OTHER_USER, "Foreign", AccountType.BANK, null, Currency.EUR);

    assertThatThrownBy(() -> service.getAccount(USER, foreign.getId())).isInstanceOf(NoSuchElementException.class);
    assertThatThrownBy(() -> service.updateAccount(USER, foreign.getId(), "Mine", AccountType.BANK, null, false))
      .isInstanceOf(NoSuchElementException.class);
    assertThatThrownBy(() -> service.deleteAccount(USER, foreign.getId())).isInstanceOf(NoSuchElementException.class);
    assertThat(accounts.findById(foreign.getId())).isPresent();
    assertThat(accounts.findById(foreign.getId()).orElseThrow().getName()).isEqualTo("Foreign");
  }

  @Test
  @DisplayName("Should only delete accounts without transactions")
  void deleteAccountRequiresNoTransactions() {
    Account used = service.createAccount(USER, "Used", AccountType.BANK, null, Currency.EUR);
    Account empty = service.createAccount(USER, "Empty", AccountType.BANK, null, Currency.EUR);
    transactions.persist(Transaction.create(USER, used.getId(), OffsetDateTime.now(), TransactionType.DEPOSIT, null, null, null,
      BigDecimal.TEN, null, null, Currency.EUR, null));

    assertThatThrownBy(() -> service.deleteAccount(USER, used.getId())).isInstanceOf(IllegalStateException.class);
    service.deleteAccount(USER, empty.getId());

    assertThat(accounts.findById(used.getId())).isPresent();
    assertThat(accounts.findById(empty.getId())).isEmpty();
  }
}
