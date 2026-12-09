package io.github.brckjr.ppmp.domain.testsupport;

import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.common.enums.TransactionType;
import io.github.brckjr.ppmp.domain.model.fx.FxRate;
import io.github.brckjr.ppmp.domain.model.instrument.Instrument;
import io.github.brckjr.ppmp.domain.model.instrument.InstrumentPrice;
import io.github.brckjr.ppmp.domain.model.shared.User;
import io.github.brckjr.ppmp.domain.model.transaction.Transaction;
import io.github.brckjr.ppmp.domain.service.analytics.BenchmarkService;
import io.github.brckjr.ppmp.domain.service.fx.FxService;
import io.github.brckjr.ppmp.domain.service.user.UserService;
import io.github.brckjr.ppmp.domain.service.valuation.PortfolioValuationService;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

/** In-memory world for the analytics services: one user, a fixed "today" and helpers to record activity. */
public class AnalyticsFixture {

  public final InMemoryTransactionRepository transactions = new InMemoryTransactionRepository();
  public final InMemoryInstrumentPriceRepository prices = new InMemoryInstrumentPriceRepository();
  public final InMemoryInstrumentRepository instruments = new InMemoryInstrumentRepository();
  public final InMemoryFxRateRepository fxRates = new InMemoryFxRateRepository();
  public final InMemoryUserRepository users = new InMemoryUserRepository();
  public final UUID userId;
  private final LocalDate today;

  public AnalyticsFixture(LocalDate today, Currency baseCurrency) {
    this.today = today;
    User user = users.persist(User.register("analytics@ppmp.local", "analytics", "hash"));
    user.changeBaseCurrency(baseCurrency);
    this.userId = user.getId();
  }

  public PortfolioValuationService valuationService() {
    Clock clock = Clock.fixed(today.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    return new PortfolioValuationService(transactions, prices, new UserService(users), new FxService(fxRates), clock);
  }

  public BenchmarkService benchmarkService() {
    return new BenchmarkService(instruments, prices);
  }

  public Instrument instrument(String ticker, String currency, String type, String sector, String region) {
    return instruments.persist(Instrument.create(ticker, ticker, currency, null, null, null, region, sector, type));
  }

  public void deposit(String date, String amount, Currency currency) {
    record(date, TransactionType.DEPOSIT, null, null, null, amount, currency);
  }

  public void withdraw(String date, String amount, Currency currency) {
    record(date, TransactionType.WITHDRAWAL, null, null, null, amount, currency);
  }

  public void buy(String date, Instrument instrument, String quantity, String unitPrice, Currency currency) {
    record(date, TransactionType.BUY, instrument, quantity, unitPrice,
        new BigDecimal(quantity).multiply(new BigDecimal(unitPrice)).toPlainString(), currency);
  }

  public void sell(String date, Instrument instrument, String quantity, String unitPrice, Currency currency) {
    record(date, TransactionType.SELL, instrument, quantity, unitPrice,
        new BigDecimal(quantity).multiply(new BigDecimal(unitPrice)).toPlainString(), currency);
  }

  public void close(Instrument instrument, String date, String close) {
    BigDecimal value = new BigDecimal(close);
    prices.persist(InstrumentPrice.create(instrument, LocalDate.parse(date), value, value, value, value, null, 0L,
        instrument.getCurrency(), "test"));
  }

  public void fx(Currency base, Currency quote, String date, String rate) {
    fxRates.persist(FxRate.create(base, quote, LocalDate.parse(date), new BigDecimal(rate), "test"));
  }

  private void record(String date, TransactionType type, Instrument instrument, String quantity, String unitPrice,
                      String grossAmount, Currency currency) {
    transactions.persist(Transaction.create(
        userId,
        LocalDate.parse(date).atTime(10, 0).atOffset(ZoneOffset.UTC),
        type,
        instrument,
        unitPrice == null ? null : new BigDecimal(unitPrice),
        quantity == null ? null : new BigDecimal(quantity),
        new BigDecimal(grossAmount),
        currency,
        null
    ));
  }
}
