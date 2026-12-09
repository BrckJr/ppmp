package io.github.brckjr.ppmp.app.marketdata.mapper;

import io.github.brckjr.ppmp.api.instrument.dto.PriceQuoteDto;
import io.github.brckjr.ppmp.api.marketdata.dto.FxRateDto;
import io.github.brckjr.ppmp.api.marketdata.dto.ImportResultDto;
import io.github.brckjr.ppmp.api.marketdata.dto.SyncResultDto;
import io.github.brckjr.ppmp.domain.model.fx.FxRate;
import io.github.brckjr.ppmp.domain.model.marketdata.ImportResult;
import io.github.brckjr.ppmp.domain.model.marketdata.PriceQuote;
import io.github.brckjr.ppmp.domain.model.marketdata.SyncResult;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "cdi", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface MarketDataDtoMapper {

  default PriceQuote toDomain(PriceQuoteDto dto) {
    return new PriceQuote(dto.date(), dto.open(), dto.high(), dto.low(), dto.close(), dto.adjClose(), dto.volume());
  }

  /** The request-level source wins over a row-level one, so one import shares one source. */
  default FxRate toDomain(FxRateDto dto, String source) {
    return FxRate.create(dto.baseCurrency(), dto.quoteCurrency(), dto.rateDate(), dto.rate(),
      source == null || source.isBlank() ? (dto.source() == null || dto.source().isBlank() ? "manual" : dto.source()) : source.trim());
  }

  default FxRateDto toDto(FxRate domain) {
    return new FxRateDto(domain.getBaseCurrency(), domain.getQuoteCurrency(), domain.getRateDate(), domain.getRate(), domain.getSource().orElse(null));
  }

  default ImportResultDto toDto(ImportResult domain) {
    return new ImportResultDto(domain.created(), domain.updated());
  }

  default SyncResultDto toDto(SyncResult domain) {
    return new SyncResultDto(
      domain.provider(),
      domain.providerEnabled(),
      domain.instrumentsSynced(),
      toDto(domain.prices()),
      toDto(domain.fxRates()),
      domain.errors()
    );
  }
}
