package io.github.brckjr.ppmp.domain.service.transactions;

import io.github.brckjr.ppmp.common.enums.AccountType;
import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.common.enums.TransactionType;
import io.github.brckjr.ppmp.domain.model.account.Account;
import io.github.brckjr.ppmp.domain.model.fx.FxRate;
import io.github.brckjr.ppmp.domain.model.instrument.Instrument;
import io.github.brckjr.ppmp.domain.model.shared.User;
import io.github.brckjr.ppmp.domain.model.transaction.Transaction;
import io.github.brckjr.ppmp.domain.model.transaction.TransactionMetrics;
import io.github.brckjr.ppmp.domain.service.fx.FxService;
import io.github.brckjr.ppmp.domain.service.user.UserService;
import io.github.brckjr.ppmp.domain.testsupport.InMemoryAccountRepository;
import io.github.brckjr.ppmp.domain.testsupport.InMemoryFxRateRepository;
import io.github.brckjr.ppmp.domain.testsupport.InMemoryInstrumentRepository;
import io.github.brckjr.ppmp.domain.testsupport.InMemoryTransactionRepository;
import io.github.brckjr.ppmp.domain.testsupport.InMemoryUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TransactionServiceTest {

  private static final BigDecimal TEN = new BigDecimal("10");

  private UUID user;
  private UUID otherUser;
  private InMemoryTransactionRepository repository;
  private InMemoryInstrumentRepository instruments;
  private InMemoryAccountRepository accounts;
  private InMemoryUserRepository users;
  private InMemoryFxRateRepository fxRates;
  private TransactionService service;

  @BeforeEach
  void setUp() {
    repository = new InMemoryTransactionRepository();
    instruments = new InMemoryInstrumentRepository();
    accounts = new InMemoryAccountRepository();
    users = new InMemoryUserRepository();
    fxRates = new InMemoryFxRateRepository();
    service = new TransactionService(repository, instruments, accounts, new UserService(users), new FxService(fxRates));
    User owner = users.persist(User.register("tester@ppmp.local", "tester", "hash"));
    owner.changeBaseCurrency(Currency.USD);
    user = owner.getId();
    otherUser = users.persist(User.register("other@ppmp.local", "other", "hash")).getId();
  }

  @Test
  @DisplayName("Should filter, sort, and paginate transactions correctly")
  void getAllTransactionsFiltersSortsAndPages() {
    repository.persist(transaction("2026-07-30T10:00:00Z", TransactionType.BUY, "AAPL", "100.00"));
    Transaction middle = repository.persist(transaction("2026-07-29T10:00:00Z", TransactionType.SELL, "AAPL", "50.00"));
    Transaction oldest = repository.persist(transaction("2026-07-28T10:00:00Z", TransactionType.DIVIDEND, "AAPL", "10.00"));

    List<Transaction> page = service.getAllTransactions(user, null, 2, 1);

    assertThat(page).extracting(Transaction::getId).containsExactly(middle.getId(), oldest.getId());
  }

  @Test
  @DisplayName("Should filter transactions by account")
  void getAllTransactionsFiltersByAccount() {
    Account broker = accounts.persist(Account.create(user, "Broker", AccountType.BROKERAGE, null, Currency.USD));
    Transaction booked = service.createTransaction(user, deposit(broker.getId()));
    service.createTransaction(user, deposit(null));

    assertThat(service.getAllTransactions(user, null, broker.getId(), 50, 0)).containsExactly(booked);
    assertThat(service.getAllTransactions(user, null, null, 50, 0)).hasSize(2);
  }

  @Test
  @DisplayName("Should aggregate transaction metrics correctly by given time period")
  void getTransactionMetricsAggregatesByPeriod() {
    repository.persist(transaction(OffsetDateTime.now().minusMonths(3), TransactionType.BUY, "AAPL", "100.00"));
    repository.persist(transaction(OffsetDateTime.now().minusMonths(2), TransactionType.DEPOSIT, null, "250.00"));
    repository.persist(transaction(OffsetDateTime.now().minusMonths(1), TransactionType.WITHDRAWAL, null, "40.00"));
    repository.persist(transaction(OffsetDateTime.now().minusWeeks(1), TransactionType.DIVIDEND, "AAPL", "15.00"));
    repository.persist(transaction(OffsetDateTime.now().minusYears(2), TransactionType.DIVIDEND, "AAPL", "999.00"));

    TransactionMetrics metrics = service.getTransactionMetrics(user, "1y");

    assertThat(metrics.totalDividends()).isEqualByComparingTo("15.00");
    assertThat(metrics.netCapitalInflow()).isEqualByComparingTo("210.00");
    assertThat(metrics.totalVolume()).isEqualByComparingTo("100.00");
    assertThat(metrics.currency()).isEqualTo(Currency.USD);
    assertThat(metrics.complete()).isTrue();
  }

  @Test
  @DisplayName("Should convert metrics into the base currency and flag transactions without FX rate")
  void getTransactionMetricsConvertsIntoBaseCurrency() {
    // 1 EUR = 1.10 USD
    fxRates.persist(FxRate.create(Currency.EUR, Currency.USD, LocalDate.now().minusYears(1), new BigDecimal("1.10"), "test"));
    OffsetDateTime now = OffsetDateTime.now();
    service.createTransaction(user, new NewTransaction(now, TransactionType.DEPOSIT, null, null, null, null,
      new BigDecimal("100"), Currency.EUR, null, null, new BigDecimal("2"), new BigDecimal("1")));
    service.createTransaction(user, new NewTransaction(now, TransactionType.DEPOSIT, null, null, null, null,
      new BigDecimal("50"), Currency.GBP, null, null, null, null));

    TransactionMetrics metrics = service.getTransactionMetrics(user, "all");

    assertThat(metrics.netCapitalInflow()).isEqualByComparingTo("110");
    assertThat(metrics.totalFees()).isEqualByComparingTo("2.2");
    assertThat(metrics.totalTaxes()).isEqualByComparingTo("1.1");
    assertThat(metrics.complete()).isFalse();
  }

  @Test
  @DisplayName("Should only create transactions for already known instruments")
  void createTransactionRequiresKnownInstrument() {
    Instrument known = instruments.persist(instrument("AAPL"));

    Transaction created = service.createTransaction(user, buy(known.getId(), null));

    assertThat(created.getInstrument()).contains(known);
    assertThat(created.getTicker()).isEqualTo("AAPL");
    assertThatThrownBy(() -> service.createTransaction(user, buy(UUID.randomUUID(), null)))
      .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.createTransaction(user, buy(null, null)))
      .isInstanceOf(IllegalArgumentException.class);
    assertThat(repository.count()).isEqualTo(1);
  }

  @Test
  @DisplayName("Should resolve the instrument by ticker when no id is given")
  void createTransactionResolvesTicker() {
    Instrument known = instruments.persist(instrument("AAPL"));

    assertThat(service.createTransaction(user, buy(null, " aapl ")).getInstrument()).contains(known);
    assertThatThrownBy(() -> service.createTransaction(user, buy(null, "NOPE")))
      .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @DisplayName("Should treat private instruments of other users as unknown and prefer own private ones by ticker")
  void createTransactionRespectsInstrumentVisibility() {
    Instrument foreign = instruments.persist(Instrument.create("Foreign", "PRIV", "USD", null, null, null, null, null, "STOCK", otherUser));
    Instrument global = instruments.persist(instrument("GLOB"));
    Instrument own = instruments.persist(Instrument.create("Own", "GLOB", "USD", null, null, null, null, null, "STOCK", user));

    assertThatThrownBy(() -> service.createTransaction(user, buy(foreign.getId(), null)))
      .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.createTransaction(user, buy(null, "PRIV")))
      .isInstanceOf(IllegalArgumentException.class);
    assertThat(service.createTransaction(user, buy(null, "glob")).getInstrument()).contains(own);
    assertThat(service.createTransaction(otherUser, buy(null, "GLOB")).getInstrument()).contains(global);
  }

  @Test
  @DisplayName("Should book on own active accounts only and keep fee and tax")
  void createTransactionChecksAccount() {
    Account own = accounts.persist(Account.create(user, "Broker", AccountType.BROKERAGE, null, Currency.USD));
    Account foreign = accounts.persist(Account.create(otherUser, "Foreign", AccountType.BANK, null, Currency.USD));
    Account archived = accounts.persist(Account.create(user, "Old", AccountType.BANK, null, Currency.USD));
    archived.update("Old", AccountType.BANK, null, true);
    Instrument known = instruments.persist(instrument("AAPL"));

    Transaction created = service.createTransaction(user, new NewTransaction(OffsetDateTime.now(), TransactionType.BUY,
      known.getId(), null, TEN, TEN, new BigDecimal("100"), Currency.USD, null, own.getId(), new BigDecimal("1.5"), new BigDecimal("0.25")));

    assertThat(created.getAccountId()).contains(own.getId());
    assertThat(created.getFee()).isEqualByComparingTo("1.5");
    assertThat(created.getTax()).isEqualByComparingTo("0.25");
    assertThat(created.cashImpact()).isEqualByComparingTo("-101.75");
    assertThatThrownBy(() -> service.createTransaction(user, deposit(foreign.getId())))
      .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Unknown account");
    assertThatThrownBy(() -> service.createTransaction(user, deposit(archived.getId())))
      .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("archived");
    assertThatThrownBy(() -> service.createTransaction(user, new NewTransaction(OffsetDateTime.now(), TransactionType.DEPOSIT,
      null, null, null, null, TEN, Currency.USD, null, null, new BigDecimal("-1"), null)))
      .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Fee");
  }

  @Test
  @DisplayName("Should ignore the instrument for cash transactions")
  void cashTransactionsHaveNoInstrument() {
    Instrument known = instruments.persist(instrument("AAPL"));

    Transaction created = service.createTransaction(user, new NewTransaction(OffsetDateTime.now(), TransactionType.DEPOSIT,
      known.getId(), null, null, null, TEN, Currency.USD, null, null, null, null));

    assertThat(created.getInstrument()).isEmpty();
  }

  @Test
  @DisplayName("Should never expose, aggregate or delete the transactions of another user")
  void transactionsAreIsolatedPerUser() {
    Transaction own = repository.persist(transaction("2026-07-30T10:00:00Z", TransactionType.DEPOSIT, null, "100.00"));
    Transaction foreign = repository.persist(transaction(otherUser, OffsetDateTime.now(), TransactionType.DEPOSIT, null, "5000.00"));

    assertThat(service.getAllTransactions(user, null, 50, 0)).containsExactly(own);
    assertThat(service.getTransactionById(user, foreign.getId())).isEmpty();
    assertThat(service.getTransactionMetrics(user, "all").netCapitalInflow()).isEqualByComparingTo("100.00");
    assertThat(service.deleteTransaction(user, foreign.getId())).isFalse();
    assertThat(repository.findById(foreign.getId())).isPresent();
    assertThat(service.deleteTransaction(user, own.getId())).isTrue();
  }

  private static NewTransaction buy(UUID instrumentId, String ticker) {
    return new NewTransaction(OffsetDateTime.now(), TransactionType.BUY, instrumentId, ticker, TEN, TEN, TEN, Currency.USD,
      null, null, null, null);
  }

  private static NewTransaction deposit(UUID accountId) {
    return new NewTransaction(OffsetDateTime.now(), TransactionType.DEPOSIT, null, null, null, null, TEN, Currency.USD,
      null, accountId, null, null);
  }

  private static Instrument instrument(String ticker) {
    return Instrument.create(ticker, ticker, "USD", null, null, "US", "US", "TECHNOLOGY", "STOCK");
  }

  private Transaction transaction(String timestamp, TransactionType type, String ticker, String grossAmount) {
    return transaction(OffsetDateTime.parse(timestamp), type, ticker, grossAmount);
  }

  private Transaction transaction(OffsetDateTime timestamp, TransactionType type, String ticker, String grossAmount) {
    return transaction(user, timestamp, type, ticker, grossAmount);
  }

  private static Transaction transaction(UUID userId, OffsetDateTime timestamp, TransactionType type, String ticker, String grossAmount) {
    return Transaction.create(
      userId,
      timestamp,
      type,
      ticker == null ? null : instrument(ticker),
      new BigDecimal("100.00"),
      new BigDecimal("1.00"),
      new BigDecimal(grossAmount),
      Currency.USD,
      null
    );
  }
}
