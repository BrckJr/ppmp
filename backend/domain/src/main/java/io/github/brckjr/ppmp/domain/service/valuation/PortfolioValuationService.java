package io.github.brckjr.ppmp.domain.service.valuation;

import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.common.enums.TransactionType;
import io.github.brckjr.ppmp.domain.model.instrument.Instrument;
import io.github.brckjr.ppmp.domain.model.instrument.InstrumentPrice;
import io.github.brckjr.ppmp.domain.model.transaction.Transaction;
import io.github.brckjr.ppmp.domain.model.valuation.PortfolioValuation;
import io.github.brckjr.ppmp.domain.model.valuation.ValuationPoint;
import io.github.brckjr.ppmp.domain.model.valuation.ValuedPosition;
import io.github.brckjr.ppmp.domain.repository.InstrumentPriceRepository;
import io.github.brckjr.ppmp.domain.repository.TransactionRepository;
import io.github.brckjr.ppmp.domain.service.fx.FxRateTable;
import io.github.brckjr.ppmp.domain.service.fx.FxService;
import io.github.brckjr.ppmp.domain.service.user.UserService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.*;

/**
 * Replays a user's transactions day by day and values the portfolio in the user's base currency, using the latest
 * known close (or the latest trade price if that is newer) and the FX rate of each day. Points are emitted for
 * business days only; weekend transactions are carried into the next business day.
 *
 * <p>Daily returns are time-weighted with external flows counted at the start of the day:
 * {@code r = value / (previousValue + flow) - 1}. They are {@code double}s, values and flows {@code BigDecimal}.
 */
@ApplicationScoped
public class PortfolioValuationService {

  private static final MathContext MATH_CONTEXT = MathContext.DECIMAL128;
  private static final int MONEY_SCALE = 6;
  // Below this denominator a return is not meaningful (portfolio was empty)
  private static final double MIN_RETURN_BASE = 1e-6;

  private final TransactionRepository transactionRepository;
  private final InstrumentPriceRepository priceRepository;
  private final UserService userService;
  private final FxService fxService;
  private final Clock clock;

  @Inject
  public PortfolioValuationService(
      TransactionRepository transactionRepository,
      InstrumentPriceRepository priceRepository,
      UserService userService,
      FxService fxService
  ) {
    this(transactionRepository, priceRepository, userService, fxService, Clock.systemDefaultZone());
  }

  public PortfolioValuationService(
      TransactionRepository transactionRepository,
      InstrumentPriceRepository priceRepository,
      UserService userService,
      FxService fxService,
      Clock clock
  ) {
    this.transactionRepository = transactionRepository;
    this.priceRepository = priceRepository;
    this.userService = userService;
    this.fxService = fxService;
    this.clock = clock;
  }

  public PortfolioValuation valuate(UUID userId) {
    Objects.requireNonNull(userId, "User id cannot be null");
    Currency baseCurrency = userService.getBaseCurrency(userId);
    List<Transaction> transactions = transactionRepository.findByUserId(userId).stream()
        .sorted(Comparator.comparing(Transaction::getTimestamp).thenComparing(Transaction::getCreatedAt))
        .toList();
    if (transactions.isEmpty()) {
      return PortfolioValuation.empty(baseCurrency);
    }
    LocalDate start = transactions.getFirst().getTimestamp().toLocalDate();
    LocalDate end = LocalDate.now(clock);
    if (end.isBefore(start)) {
      end = start;
    }
    return new Replay(baseCurrency, fxService.loadTable(), transactions, start, end).run();
  }

  /** Mutable state of one valuation run. */
  private final class Replay {
    private final Currency baseCurrency;
    private final FxRateTable fx;
    private final List<Transaction> transactions;
    private final LocalDate start;
    private final LocalDate end;

    private final Map<UUID, Holding> holdings = new LinkedHashMap<>();
    private final Map<Currency, BigDecimal> cash = new EnumMap<>(Currency.class);
    private final Set<Currency> missingFx = EnumSet.noneOf(Currency.class);
    private final List<ValuationPoint> points = new ArrayList<>();
    private BigDecimal contributions = BigDecimal.ZERO;
    private BigDecimal pendingFlow = BigDecimal.ZERO;
    private BigDecimal previousValue = BigDecimal.ZERO;
    private double twrIndex = 1.0;

    Replay(Currency baseCurrency, FxRateTable fx, List<Transaction> transactions, LocalDate start, LocalDate end) {
      this.baseCurrency = baseCurrency;
      this.fx = fx;
      this.transactions = transactions;
      this.start = start;
      this.end = end;
    }

    PortfolioValuation run() {
      int next = 0;
      for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
        while (next < transactions.size() && !transactions.get(next).getTimestamp().toLocalDate().isAfter(day)) {
          apply(transactions.get(next++), day);
        }
        fundShortfalls(day);
        if (isBusinessDay(day) || day.equals(end)) {
          emitPoint(day);
        }
      }
      return new PortfolioValuation(baseCurrency, List.copyOf(points), positions(), Set.copyOf(missingFx));
    }

    private void apply(Transaction transaction, LocalDate day) {
      Currency currency = transaction.getCurrency();
      cash.merge(currency, transaction.cashImpact(), BigDecimal::add);
      TransactionType type = transaction.getTransactionType();
      if (type == TransactionType.DEPOSIT || type == TransactionType.WITHDRAWAL) {
        addExternalFlow(transaction.cashImpact(), currency, day);
      }
      if (type == TransactionType.BUY || type == TransactionType.SELL) {
        Instrument instrument = transaction.getInstrument().orElseThrow();
        Holding holding = holdings.computeIfAbsent(instrument.getId(), id -> new Holding(instrument, loadPrices(id)));
        BigDecimal quantity = transaction.getQuantity().orElseThrow();
        holding.quantity = type == TransactionType.BUY
            ? holding.quantity.add(quantity)
            // Overselling is clamped instead of creating a short position
            : holding.quantity.subtract(quantity).max(BigDecimal.ZERO);
        holding.tradePrice = transaction.getUnitPrice().orElseThrow();
        holding.tradeCurrency = currency;
        holding.tradeDate = day;
      }
    }

    /** Cash never goes negative: a shortfall is treated as money brought in from outside. */
    private void fundShortfalls(LocalDate day) {
      for (Map.Entry<Currency, BigDecimal> entry : cash.entrySet()) {
        if (entry.getValue().signum() < 0) {
          addExternalFlow(entry.getValue().negate(), entry.getKey(), day);
          entry.setValue(BigDecimal.ZERO);
        }
      }
    }

    private void addExternalFlow(BigDecimal amount, Currency currency, LocalDate day) {
      toBase(amount, currency, day).ifPresent(converted -> {
        pendingFlow = pendingFlow.add(converted);
        contributions = contributions.add(converted);
      });
    }

    private void emitPoint(LocalDate day) {
      BigDecimal cashValue = BigDecimal.ZERO;
      for (Map.Entry<Currency, BigDecimal> entry : cash.entrySet()) {
        cashValue = cashValue.add(toBase(entry.getValue(), entry.getKey(), day).orElse(BigDecimal.ZERO));
      }
      BigDecimal securities = BigDecimal.ZERO;
      for (Holding holding : holdings.values()) {
        securities = securities.add(holding.marketValue(day).orElse(BigDecimal.ZERO));
      }
      BigDecimal value = securities.add(cashValue);
      double base = previousValue.add(pendingFlow).doubleValue();
      double dailyReturn = points.isEmpty() || base < MIN_RETURN_BASE ? 0.0 : value.doubleValue() / base - 1;
      twrIndex *= 1 + dailyReturn;
      points.add(new ValuationPoint(day, money(value), money(cashValue), money(contributions), money(pendingFlow), dailyReturn, twrIndex));
      previousValue = value;
      pendingFlow = BigDecimal.ZERO;
    }

    private List<ValuedPosition> positions() {
      return holdings.values().stream()
          .filter(holding -> holding.quantity.signum() > 0)
          .map(holding -> {
            PriceQuote quote = holding.quote(end);
            BigDecimal marketValue = holding.marketValue(end).map(this::money).orElse(null);
            return new ValuedPosition(holding.instrument, holding.quantity, quote.price, quote.date, marketValue, quote.fromTrade);
          })
          .toList();
    }

    private Optional<BigDecimal> toBase(BigDecimal amount, Currency currency, LocalDate day) {
      if (amount.signum() == 0) {
        return Optional.of(BigDecimal.ZERO);
      }
      Optional<BigDecimal> converted = fx.convert(amount, currency, baseCurrency, day);
      if (converted.isEmpty()) {
        missingFx.add(currency);
      }
      return converted;
    }

    private BigDecimal money(BigDecimal amount) {
      return amount.setScale(MONEY_SCALE, RoundingMode.HALF_EVEN);
    }

    private NavigableMap<LocalDate, BigDecimal> loadPrices(UUID instrumentId) {
      NavigableMap<LocalDate, BigDecimal> closes = new TreeMap<>();
      for (InstrumentPrice price : priceRepository.findByInstrumentId(instrumentId, start, end)) {
        closes.put(price.getPriceDate(), price.getClose());
      }
      return closes;
    }

    private final class Holding {
      private final Instrument instrument;
      private final Currency quoteCurrency;
      private final NavigableMap<LocalDate, BigDecimal> closes;
      private BigDecimal quantity = BigDecimal.ZERO;
      private BigDecimal tradePrice;
      private Currency tradeCurrency;
      private LocalDate tradeDate;

      Holding(Instrument instrument, NavigableMap<LocalDate, BigDecimal> closes) {
        this.instrument = instrument;
        this.quoteCurrency = Currency.fromCode(instrument.getCurrency()).orElse(null);
        this.closes = closes;
      }

      /** Latest close on or before the day, unless a trade on a later day is fresher. */
      PriceQuote quote(LocalDate day) {
        Map.Entry<LocalDate, BigDecimal> close = closes.floorEntry(day);
        boolean useClose = close != null && quoteCurrency != null && !close.getKey().isBefore(tradeDate);
        return useClose
            ? new PriceQuote(close.getValue(), quoteCurrency, close.getKey(), false)
            : new PriceQuote(tradePrice, tradeCurrency, tradeDate, true);
      }

      Optional<BigDecimal> marketValue(LocalDate day) {
        if (quantity.signum() == 0) {
          return Optional.of(BigDecimal.ZERO);
        }
        PriceQuote quote = quote(day);
        return toBase(quantity.multiply(quote.price, MATH_CONTEXT), quote.currency, day);
      }
    }
  }

  private record PriceQuote(BigDecimal price, Currency currency, LocalDate date, boolean fromTrade) {
  }

  private static boolean isBusinessDay(LocalDate day) {
    DayOfWeek dayOfWeek = day.getDayOfWeek();
    return dayOfWeek != DayOfWeek.SATURDAY && dayOfWeek != DayOfWeek.SUNDAY;
  }
}
