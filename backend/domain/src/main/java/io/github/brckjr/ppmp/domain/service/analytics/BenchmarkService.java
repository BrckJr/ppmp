package io.github.brckjr.ppmp.domain.service.analytics;

import io.github.brckjr.ppmp.common.enums.ReferenceIndex;
import io.github.brckjr.ppmp.domain.model.instrument.InstrumentPrice;
import io.github.brckjr.ppmp.domain.repository.InstrumentPriceRepository;
import io.github.brckjr.ppmp.domain.repository.InstrumentRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.LocalDate;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;

/** Daily benchmark levels from the global instrument registered under the benchmark's ticker. */
@ApplicationScoped
public class BenchmarkService {

  private final InstrumentRepository instrumentRepository;
  private final InstrumentPriceRepository priceRepository;

  @Inject
  public BenchmarkService(InstrumentRepository instrumentRepository, InstrumentPriceRepository priceRepository) {
    this.instrumentRepository = instrumentRepository;
    this.priceRepository = priceRepository;
  }

  /** Adjusted close (close if not adjusted) per date; empty if the benchmark instrument or its prices are missing. */
  public NavigableMap<LocalDate, Double> levels(ReferenceIndex benchmark, LocalDate from, LocalDate to) {
    Objects.requireNonNull(benchmark, "Benchmark cannot be null");
    NavigableMap<LocalDate, Double> levels = new TreeMap<>();
    instrumentRepository.findByTicker(benchmark.getTicker(), null).ifPresent(instrument -> {
      // One week of lead time, so the level at the start of the range is known even after a holiday
      for (InstrumentPrice price : priceRepository.findByInstrumentId(instrument.getId(), from.minusDays(7), to)) {
        levels.put(price.getPriceDate(), price.getAdjClose().orElse(price.getClose()).doubleValue());
      }
    });
    return levels;
  }
}
