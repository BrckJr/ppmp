package io.github.brckjr.ppmp.domain.service.marketdata;

import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.domain.model.instrument.Instrument;
import io.github.brckjr.ppmp.domain.model.marketdata.PriceQuote;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Port to an external market data source (e.g. a REST API). An adapter implements this interface as a CDI bean;
 * without one, {@link NoMarketDataProvider} is active and only manual / CSV imports fill the price tables.
 */
public interface MarketDataProvider {

  /** Short identifier, stored as the {@code source} of imported rows (max. 50 characters). */
  String name();

  boolean isEnabled();

  /** Daily prices of the instrument in its own currency within the inclusive date range. */
  List<PriceQuote> fetchDailyPrices(Instrument instrument, LocalDate from, LocalDate to);

  /** Daily rates (1 {@code base} = rate {@code quote}) within the inclusive date range, keyed by date. */
  Map<LocalDate, BigDecimal> fetchFxRates(Currency base, Currency quote, LocalDate from, LocalDate to);
}
