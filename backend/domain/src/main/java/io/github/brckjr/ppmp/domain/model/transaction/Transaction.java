package io.github.brckjr.ppmp.domain.model.transaction;

import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.common.enums.TransactionType;
import io.github.brckjr.ppmp.domain.model.BaseModel;
import io.github.brckjr.ppmp.domain.model.instrument.Instrument;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * One portfolio event. {@code grossAmount} is the trade value (quantity × unit price) or the gross dividend / cash
 * amount; {@code fee} and {@code tax} are always non-negative and come on top (buys, withdrawals) or are deducted
 * (sells, dividends, deposits). Taxes on buys are transaction taxes and part of the cost basis; taxes on sells and
 * dividends are withholding taxes and do not change the (pre-tax) realized gain.
 */
public class Transaction extends BaseModel {

  private final UUID userId;
  private final UUID accountId;
  private final OffsetDateTime timestamp;
  private final TransactionType transactionType;
  private final Instrument instrument;
  private final BigDecimal quantity;
  private final BigDecimal unitPrice;
  private final BigDecimal grossAmount;
  private final BigDecimal fee;
  private final BigDecimal tax;
  private final Currency currency;
  private final String comment;

  private Transaction(
      UUID userId,
      UUID accountId,
      OffsetDateTime timestamp,
      TransactionType transactionType,
      Instrument instrument,
      BigDecimal unitPrice,
      BigDecimal quantity,
      BigDecimal grossAmount,
      BigDecimal fee,
      BigDecimal tax,
      Currency currency,
      String comment
  ) {
    super();
    this.userId = userId;
    this.accountId = accountId;
    this.timestamp = timestamp;
    this.transactionType = transactionType;
    this.instrument = instrument;
    this.unitPrice = unitPrice;
    this.quantity = quantity;
    this.grossAmount = grossAmount;
    this.fee = fee;
    this.tax = tax;
    this.currency = currency;
    this.comment = comment;
  }

  private Transaction(
      UUID id,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt,
      UUID userId,
      UUID accountId,
      OffsetDateTime timestamp,
      TransactionType transactionType,
      Instrument instrument,
      BigDecimal unitPrice,
      BigDecimal quantity,
      BigDecimal grossAmount,
      BigDecimal fee,
      BigDecimal tax,
      Currency currency,
      String comment
  ) {
    super(id, createdAt, updatedAt);
    this.userId = userId;
    this.accountId = accountId;
    this.timestamp = timestamp;
    this.transactionType = transactionType;
    this.instrument = instrument;
    this.unitPrice = unitPrice;
    this.quantity = quantity;
    this.grossAmount = grossAmount;
    this.fee = fee;
    this.tax = tax;
    this.currency = currency;
    this.comment = comment;
  }

  /** Creates a transaction without account, fee and tax. */
  public static Transaction create(
      UUID userId,
      OffsetDateTime timestamp,
      TransactionType transactionType,
      Instrument instrument,
      BigDecimal unitPrice,
      BigDecimal quantity,
      BigDecimal grossAmount,
      Currency currency,
      String comment
  ) {
    return create(userId, null, timestamp, transactionType, instrument, unitPrice, quantity, grossAmount, null, null, currency, comment);
  }

  public static Transaction create(
      UUID userId,
      UUID accountId,
      OffsetDateTime timestamp,
      TransactionType transactionType,
      Instrument instrument,
      BigDecimal unitPrice,
      BigDecimal quantity,
      BigDecimal grossAmount,
      BigDecimal fee,
      BigDecimal tax,
      Currency currency,
      String comment
  ) {
    Objects.requireNonNull(userId, "User id cannot be null");
    Objects.requireNonNull(timestamp, "Timestamp cannot be null");
    Objects.requireNonNull(currency, "Currency cannot be null");
    Objects.requireNonNull(grossAmount, "Gross Amount cannot be null");
    Objects.requireNonNull(transactionType, "Transaction Type cannot be null");
    if (grossAmount.signum() <= 0) {
      throw new IllegalArgumentException("Gross Amount must be positive");
    }
    BigDecimal normalizedFee = nonNegative("Fee", fee);
    BigDecimal normalizedTax = nonNegative("Tax", tax);
    boolean requiresInstrument = transactionType == TransactionType.BUY
      || transactionType == TransactionType.SELL
      || transactionType == TransactionType.DIVIDEND;
    if (requiresInstrument) {
      if (instrument == null) {
        throw new IllegalArgumentException("Instrument is required for buy, sell and dividend transactions");
      }
    } else {
      instrument = null;
    }
    if (transactionType == TransactionType.BUY || transactionType == TransactionType.SELL) {
      if (quantity == null || quantity.signum() <= 0) {
        throw new IllegalArgumentException("Quantity must be positive for buy and sell transactions");
      }
      if (unitPrice == null || unitPrice.signum() <= 0) {
        throw new IllegalArgumentException("Unit price must be positive for buy and sell transactions");
      }
    }
    if (comment != null && comment.length() > 255) {
      throw new IllegalArgumentException("Comment cannot exceed 255 characters");
    }
    return new Transaction(userId, accountId, timestamp, transactionType, instrument, unitPrice, quantity, grossAmount,
      normalizedFee, normalizedTax, currency, comment);
  }

  public static Transaction reconstitute(
      UUID id,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt,
      UUID userId,
      UUID accountId,
      OffsetDateTime timestamp,
      TransactionType transactionType,
      Instrument instrument,
      BigDecimal unitPrice,
      BigDecimal quantity,
      BigDecimal grossAmount,
      BigDecimal fee,
      BigDecimal tax,
      Currency currency,
      String comment
  ) {
    Objects.requireNonNull(id, "Id cannot be null");
    Objects.requireNonNull(createdAt, "CreatedAt cannot be null");
    Objects.requireNonNull(updatedAt, "UpdatedAt cannot be null");
    Objects.requireNonNull(userId, "User id cannot be null");
    Objects.requireNonNull(timestamp, "Timestamp cannot be null");
    Objects.requireNonNull(currency, "Currency cannot be null");
    Objects.requireNonNull(grossAmount, "Gross Amount cannot be null");
    Objects.requireNonNull(transactionType, "Transaction Type cannot be null");
    return new Transaction(
        id,
        createdAt,
        updatedAt,
        userId,
        accountId,
        timestamp,
        transactionType,
        instrument,
        unitPrice,
        quantity,
        grossAmount,
        fee == null ? BigDecimal.ZERO : fee,
        tax == null ? BigDecimal.ZERO : tax,
        currency,
        comment
    );
  }

  private static BigDecimal nonNegative(String field, BigDecimal value) {
    if (value == null) {
      return BigDecimal.ZERO;
    }
    if (value.signum() < 0) {
      throw new IllegalArgumentException(field + " must not be negative");
    }
    return value;
  }

  // --- Domain Behaviors ---

  /**
   * Change of the cash balance caused by this transaction, in the transaction currency: buys and withdrawals take
   * cash out (incl. fee and tax), sells, dividends and deposits bring cash in (minus fee and tax).
   */
  public BigDecimal cashImpact() {
    BigDecimal costs = fee.add(tax);
    return switch (transactionType) {
      case BUY, WITHDRAWAL -> grossAmount.add(costs).negate();
      case SELL, DIVIDEND, DEPOSIT -> grossAmount.subtract(costs);
    };
  }

  /** Amount added to the cost basis by a buy: trade value plus fee and transaction tax. */
  public BigDecimal acquisitionCost() {
    return grossAmount.add(fee).add(tax);
  }

  /** Proceeds of a sell relevant for the (pre-tax) realized gain: trade value minus fee. */
  public BigDecimal disposalProceeds() {
    return grossAmount.subtract(fee);
  }

  // --- Getters ---

  public UUID getUserId() {
    return userId;
  }

  public Optional<UUID> getAccountId() {
    return Optional.ofNullable(accountId);
  }

  public Optional<Instrument> getInstrument() {
    return Optional.ofNullable(instrument);
  }

  public String getTicker() {
    return instrument == null ? null : instrument.getTicker().orElse(null);
  }

  public TransactionType getTransactionType() {
    return transactionType;
  }

  public OffsetDateTime getTimestamp() {
    return timestamp;
  }

  public Optional<BigDecimal> getUnitPrice() {
    return Optional.ofNullable(unitPrice);
  }

  public Optional<BigDecimal> getQuantity() {
    return Optional.ofNullable(quantity);
  }

  public BigDecimal getGrossAmount() {
    return grossAmount;
  }

  public BigDecimal getFee() {
    return fee;
  }

  public BigDecimal getTax() {
    return tax;
  }

  public Currency getCurrency() {
    return currency;
  }

  public Optional<String> getComment() {
    return Optional.ofNullable(comment);
  }

}
