package io.github.brckjr.ppmp.domain.service.transactions;

import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.common.enums.TransactionType;
import io.github.brckjr.ppmp.domain.model.account.Account;
import io.github.brckjr.ppmp.domain.model.instrument.Instrument;
import io.github.brckjr.ppmp.domain.model.transaction.Transaction;
import io.github.brckjr.ppmp.domain.model.transaction.TransactionMetrics;
import io.github.brckjr.ppmp.domain.repository.AccountRepository;
import io.github.brckjr.ppmp.domain.repository.InstrumentRepository;
import io.github.brckjr.ppmp.domain.repository.TransactionRepository;
import io.github.brckjr.ppmp.domain.service.fx.FxRateTable;
import io.github.brckjr.ppmp.domain.service.fx.FxService;
import io.github.brckjr.ppmp.domain.service.user.UserService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

@ApplicationScoped
public class TransactionService {

  private static final MathContext MATH_CONTEXT = MathContext.DECIMAL128;
  private static final int MONEY_SCALE = 6;

  private final TransactionRepository repository;
  private final InstrumentRepository instrumentRepository;
  private final AccountRepository accountRepository;
  private final UserService userService;
  private final FxService fxService;

  @Inject
  public TransactionService(
    TransactionRepository repository,
    InstrumentRepository instrumentRepository,
    AccountRepository accountRepository,
    UserService userService,
    FxService fxService
  ) {
    this.repository = repository;
    this.instrumentRepository = instrumentRepository;
    this.accountRepository = accountRepository;
    this.userService = userService;
    this.fxService = fxService;
  }

  public List<Transaction> getAllTransactions(UUID userId, TransactionType type, int limit, int offset) {
    return getAllTransactions(userId, type, null, limit, offset);
  }

  /** Newest first; optionally only one type and / or one account. */
  public List<Transaction> getAllTransactions(UUID userId, TransactionType type, UUID accountId, int limit, int offset) {
    int normalizedLimit = Math.max(limit, 0);
    int normalizedOffset = Math.max(offset, 0);

    Objects.requireNonNull(userId, "User id cannot be null");

    return repository.findByUserId(userId).stream()
      .sorted(Comparator
        .comparing(Transaction::getTimestamp)
        .reversed()
        .thenComparing(Transaction::getCreatedAt, Comparator.reverseOrder())
        .thenComparing(Transaction::getId, Comparator.reverseOrder()))
      .filter(transaction -> type == null || transaction.getTransactionType() == type)
      .filter(transaction -> accountId == null || transaction.getAccountId().filter(accountId::equals).isPresent())
      .skip(normalizedOffset)
      .limit(normalizedLimit)
      .toList();
  }

  public Optional<Transaction> getTransactionById(UUID userId, UUID id) {
    Objects.requireNonNull(userId, "User id cannot be null");
    Objects.requireNonNull(id, "Transaction id cannot be null");
    return repository.findByIdAndUserId(id, userId);
  }

  public Transaction createTransaction(UUID userId, NewTransaction command) {
    Objects.requireNonNull(userId, "User id cannot be null");
    Objects.requireNonNull(command, "Transaction cannot be null");
    Instrument instrument = null;
    // Instruments the user cannot see are treated as unknown, so private instruments of others stay hidden
    if (command.instrumentId() != null) {
      instrument = instrumentRepository.findById(command.instrumentId())
        .filter(candidate -> candidate.isVisibleTo(userId))
        .orElseThrow(() -> new IllegalArgumentException("Unknown instrument: " + command.instrumentId()));
    } else if (command.ticker() != null && !command.ticker().isBlank()) {
      String normalized = command.ticker().trim().toUpperCase(java.util.Locale.ROOT);
      instrument = instrumentRepository.findByTicker(normalized, userId)
        .or(() -> instrumentRepository.findByTicker(normalized, null))
        .orElseThrow(() -> new IllegalArgumentException("Unknown instrument ticker: " + normalized));
    }
    if (command.accountId() != null) {
      Account account = accountRepository.findByIdAndUserId(command.accountId(), userId)
        .orElseThrow(() -> new IllegalArgumentException("Unknown account: " + command.accountId()));
      if (account.isArchived()) {
        throw new IllegalArgumentException("Account '" + account.getName() + "' is archived and accepts no new transactions");
      }
    }
    return repository.persist(Transaction.create(
      userId,
      command.accountId(),
      command.timestamp(),
      command.type(),
      instrument,
      command.unitPrice(),
      command.quantity(),
      command.grossAmount(),
      command.fee(),
      command.tax(),
      command.currency(),
      command.comment()
    ));
  }

  public boolean deleteTransaction(UUID userId, UUID id) {
    Objects.requireNonNull(userId, "User id cannot be null");
    Objects.requireNonNull(id, "Transaction id cannot be null");

    if (repository.findByIdAndUserId(id, userId).isEmpty()) {
      return false;
    }

    repository.deleteById(id);
    return true;
  }

  public TransactionMetrics getTransactionMetrics(UUID userId, String period) {
    List<Transaction> transactions = transactionsForPeriod(userId, period);
    Currency baseCurrency = userService.getBaseCurrency(userId);
    FxRateTable fxRates = fxService.loadTable();

    BigDecimal totalDividends = BigDecimal.ZERO;
    BigDecimal netCapitalInflow = BigDecimal.ZERO;
    BigDecimal totalVolume = BigDecimal.ZERO;
    BigDecimal totalFees = BigDecimal.ZERO;
    BigDecimal totalTaxes = BigDecimal.ZERO;
    boolean complete = true;
    for (Transaction transaction : transactions) {
      Optional<BigDecimal> rate = fxRates.rate(transaction.getCurrency(), baseCurrency, transaction.getTimestamp().toLocalDate());
      if (rate.isEmpty()) {
        complete = false;
        continue;
      }
      BigDecimal fx = rate.get();
      BigDecimal gross = transaction.getGrossAmount().multiply(fx, MATH_CONTEXT);
      totalFees = totalFees.add(transaction.getFee().multiply(fx, MATH_CONTEXT));
      totalTaxes = totalTaxes.add(transaction.getTax().multiply(fx, MATH_CONTEXT));
      switch (transaction.getTransactionType()) {
        case DIVIDEND -> totalDividends = totalDividends.add(gross);
        case DEPOSIT -> netCapitalInflow = netCapitalInflow.add(gross);
        case WITHDRAWAL -> netCapitalInflow = netCapitalInflow.subtract(gross);
        case BUY, SELL -> totalVolume = totalVolume.add(gross.abs());
      }
    }
    return new TransactionMetrics(
      round(totalDividends), round(netCapitalInflow), round(totalVolume), round(totalFees), round(totalTaxes), baseCurrency, complete);
  }

  private static BigDecimal round(BigDecimal amount) {
    return amount.setScale(MONEY_SCALE, RoundingMode.HALF_EVEN);
  }

  private List<Transaction> transactionsForPeriod(UUID userId, String period) {
    Objects.requireNonNull(userId, "User id cannot be null");
    OffsetDateTime start = resolvePeriodStart(period);
    return repository.findByUserId(userId).stream()
      .filter(transaction -> start == null || !transaction.getTimestamp().isBefore(start))
      .toList();
  }

  private OffsetDateTime resolvePeriodStart(String period) {
    String normalized = period == null ? "ytd" : period.trim().toLowerCase();
    OffsetDateTime now = OffsetDateTime.now();

    return switch (normalized) {
      case "all" -> null;
      case "1y" -> now.minusYears(1);
      case "ytd" -> now.with(TemporalAdjusters.firstDayOfYear()).toLocalDate().atStartOfDay().atOffset(now.getOffset());
      default -> throw new IllegalArgumentException("Unsupported transaction metrics period: " + period);
    };
  }

}
