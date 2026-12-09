package io.github.brckjr.ppmp.domain.model.valuation;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Portfolio state at the end of one business day, in the base currency.
 *
 * @param value            securities at market value plus cash
 * @param cash             cash balance (never negative, see {@link PortfolioValuation})
 * @param netContributions cumulative external money in (deposits and implicit funding) minus withdrawals
 * @param externalFlow     external money that arrived since the previous point (counted at the start of the day)
 * @param dailyReturn      time-weighted return since the previous point, flows removed (fraction)
 * @param twrIndex         cumulative time-weighted return index, 1.0 at the first point
 */
public record ValuationPoint(
    LocalDate date,
    BigDecimal value,
    BigDecimal cash,
    BigDecimal netContributions,
    BigDecimal externalFlow,
    double dailyReturn,
    double twrIndex
) {
}
