package io.github.brckjr.ppmp.domain.service.marketdata;

import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.domain.model.instrument.Instrument;
import io.github.brckjr.ppmp.domain.model.marketdata.PriceQuote;
import io.quarkus.arc.DefaultBean;
import jakarta.enterprise.context.ApplicationScoped;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Active as long as no real provider adapter is deployed; delivers nothing. */
@DefaultBean
@ApplicationScoped
public class NoMarketDataProvider implements MarketDataProvider {

  @Override
  public String name() {
    return "none";
  }

  @Override
  public boolean isEnabled() {
    return false;
  }

  @Override
  public List<PriceQuote> fetchDailyPrices(Instrument instrument, LocalDate from, LocalDate to) {
    return List.of();
  }

  @Override
  public Map<LocalDate, BigDecimal> fetchFxRates(Currency base, Currency quote, LocalDate from, LocalDate to) {
    return Map.of();
  }
}
