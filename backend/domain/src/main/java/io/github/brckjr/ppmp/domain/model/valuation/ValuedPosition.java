package io.github.brckjr.ppmp.domain.model.valuation;

import io.github.brckjr.ppmp.domain.model.instrument.Instrument;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * An open position on the valuation date.
 *
 * @param marketValue    value in the base currency; null if the price could not be converted
 * @param priceFromTrade true if no market price newer than the last trade exists and the trade price was used
 */
public record ValuedPosition(
    Instrument instrument,
    BigDecimal quantity,
    BigDecimal price,
    LocalDate priceDate,
    BigDecimal marketValue,
    boolean priceFromTrade
) {
}
