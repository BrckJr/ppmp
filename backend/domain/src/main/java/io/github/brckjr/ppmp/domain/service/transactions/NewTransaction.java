package io.github.brckjr.ppmp.domain.service.transactions;

import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.common.enums.TransactionType;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Input for recording a transaction. The instrument is referenced by id or, alternatively, by ticker; account, fee
 * and tax are optional.
 */
public record NewTransaction(
    OffsetDateTime timestamp,
    TransactionType type,
    UUID instrumentId,
    String ticker,
    BigDecimal unitPrice,
    BigDecimal quantity,
    BigDecimal grossAmount,
    Currency currency,
    String comment,
    UUID accountId,
    BigDecimal fee,
    BigDecimal tax
) {
}
