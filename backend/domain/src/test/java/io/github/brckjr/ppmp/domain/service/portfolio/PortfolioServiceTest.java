package io.github.brckjr.ppmp.domain.service.portfolio;

import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.common.enums.TransactionType;
import io.github.brckjr.ppmp.domain.model.holding.HoldingDetail;
import io.github.brckjr.ppmp.domain.model.instrument.Instrument;
import io.github.brckjr.ppmp.domain.model.instrument.InstrumentPrice;
import io.github.brckjr.ppmp.domain.model.transaction.Transaction;
import io.github.brckjr.ppmp.domain.repository.TransactionRepository;
import io.github.brckjr.ppmp.domain.testsupport.InMemoryInstrumentPriceRepository;
import io.github.brckjr.ppmp.domain.testsupport.InMemoryTransactionRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PortfolioServiceTest {

  private static final UUID USER = UUID.randomUUID();

  private final InMemoryTransactionRepository transactions = new InMemoryTransactionRepository();
  private final InMemoryInstrumentPriceRepository prices = new InMemoryInstrumentPriceRepository();
  private final PortfolioService service = new PortfolioService(transactions, prices);
  private final Map<String, Instrument> instruments = new HashMap<>();

  @Test
  void derivesOpenPositionAndPerformanceFromBuysSellsAndLatestQuote() {
    Instrument instrument = instrument("EXM");
    transactions.persist(transaction("2026-01-01T00:00:00Z", TransactionType.BUY, "EXM", "10", "1000"));
    transactions.persist(transaction("2026-01-02T00:00:00Z", TransactionType.SELL, "EXM", "4", "500"));
    transactions.persist(transaction("2026-01-03T00:00:00Z", TransactionType.BUY, "EXM", "2", "300"));
    prices.persist(InstrumentPrice.create(instrument, LocalDate.parse("2026-01-04"), decimal("120"), decimal("130"), decimal("110"), decimal("125"), null, 100L, "USD", "test"));
    prices.persist(InstrumentPrice.create(instrument, LocalDate.parse("2026-01-03"), decimal("980"), decimal("990"), decimal("970"), decimal("985"), null, 100L, "USD", "late-import"));

    HoldingDetail holding = service.getHolding(USER, "exm").orElseThrow();

    assertThat(service.getHoldings(USER).holdings()).containsExactly(holding);
    assertThat(holding.id()).isEqualTo(instrument.getId());
    assertThat(holding.shares()).isEqualByComparingTo("8");
    assertThat(holding.costBasis()).isEqualByComparingTo("900");
    assertThat(holding.avgCost()).isEqualByComparingTo("112.5");
    assertThat(holding.marketValue()).isEqualByComparingTo("1000");
    assertThat(holding.unrealizedGain()).isEqualByComparingTo("100");
    assertThat(holding.unrealizedGainPct()).isEqualByComparingTo("11.11111111111111111111111111111111");
    assertThat(holding.realizedGain()).isEqualByComparingTo("100");
    assertThat(holding.priceAvailable()).isTrue();
  }

  @Test
  void includesFeesAndBuyTaxesInCostBasisAndFeesInRealizedGain() {
    Instrument instrument = instrument("FEE");
    transactions.persist(Transaction.create(USER, null, OffsetDateTime.parse("2026-01-01T00:00:00Z"), TransactionType.BUY, instrument,
        decimal("100"), decimal("10"), decimal("1000"), decimal("5"), decimal("2"), Currency.USD, null));
    // Withholding tax on the sale does not reduce the pre-tax realized gain
    transactions.persist(Transaction.create(USER, null, OffsetDateTime.parse("2026-01-02T00:00:00Z"), TransactionType.SELL, instrument,
        decimal("120"), decimal("5"), decimal("600"), decimal("3"), decimal("20"), Currency.USD, null));

    HoldingDetail holding = service.getHolding(USER, "FEE").orElseThrow();

    assertThat(holding.shares()).isEqualByComparingTo("5");
    assertThat(holding.costBasis()).isEqualByComparingTo("503.5");
    assertThat(holding.avgCost()).isEqualByComparingTo("100.7");
    assertThat(holding.realizedGain()).isEqualByComparingTo("93.5");
  }

  @Test
  void omitsClosedPositionsAndMarksQuoteUnavailableWhenNoPriceExists() {
    transactions.persist(transaction("2026-01-01T00:00:00Z", TransactionType.BUY, "OPEN", "2", "20"));
    transactions.persist(transaction("2026-01-02T00:00:00Z", TransactionType.SELL, "CLOSED", "1", "15"));
    transactions.persist(transaction("2026-01-01T00:00:00Z", TransactionType.BUY, "CLOSED", "1", "10"));

    assertThat(service.getHoldings(USER).holdings()).hasSize(1);
    HoldingDetail holding = service.getHolding(USER, "OPEN").orElseThrow();
    assertThat(holding.priceAvailable()).isFalse();
    assertThat(holding.price()).isNull();
    assertThat(holding.marketValue()).isNull();
    assertThat(holding.costBasis()).isEqualByComparingTo("20");
    assertThat(service.getHolding(USER, "CLOSED")).isEmpty();
  }

  @Test
  void ignoresTradesOfOtherUsers() {
    transactions.persist(transaction(UUID.randomUUID(), "2026-01-01T00:00:00Z", TransactionType.BUY, instrument("SECRET"), "5", "500"));

    assertThat(service.getHoldings(USER).holdings()).isEmpty();
    assertThat(service.getHolding(USER, "SECRET")).isEmpty();
  }

  @Test
  void keepsPrivateInstrumentsWithTheSameTickerApart() {
    UUID otherUser = UUID.randomUUID();
    Instrument mine = Instrument.create("Mine", "FUND", "USD", null, null, null, null, null, "ETF", USER);
    Instrument theirs = Instrument.create("Theirs", "FUND", "USD", null, null, null, null, null, "ETF", otherUser);
    transactions.persist(transaction(USER, "2026-01-01T00:00:00Z", TransactionType.BUY, mine, "1", "100"));
    transactions.persist(transaction(otherUser, "2026-01-01T00:00:00Z", TransactionType.BUY, theirs, "1", "100"));
    prices.persist(InstrumentPrice.create(theirs, LocalDate.parse("2026-01-02"), decimal("999"), decimal("999"), decimal("999"), decimal("999"), null, 0L, "USD", "test"));

    HoldingDetail holding = service.getHolding(USER, "FUND").orElseThrow();

    assertThat(holding.id()).isEqualTo(mine.getId());
    assertThat(holding.name()).isEqualTo("Mine");
    assertThat(holding.priceAvailable()).isFalse();
  }

  private Instrument instrument(String ticker) {
    return instruments.computeIfAbsent(ticker, key -> Instrument.create(key, key, "USD", null, null, "US", "US", "TECHNOLOGY", "STOCK"));
  }

  private Transaction transaction(String timestamp, TransactionType type, String ticker, String quantity, String grossAmount) {
    return transaction(USER, timestamp, type, instrument(ticker), quantity, grossAmount);
  }

  private static Transaction transaction(UUID userId, String timestamp, TransactionType type, Instrument instrument, String quantity, String grossAmount) {
    return Transaction.create(
        userId,
        OffsetDateTime.parse(timestamp),
        type,
        instrument,
        decimal("100"),
        decimal(quantity),
        decimal(grossAmount),
        Currency.USD,
        null
    );
  }

  private static BigDecimal decimal(String value) {
    return new BigDecimal(value);
  }

}
