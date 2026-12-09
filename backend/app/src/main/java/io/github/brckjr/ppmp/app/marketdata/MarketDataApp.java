package io.github.brckjr.ppmp.app.marketdata;

import io.github.brckjr.ppmp.api.marketdata.MarketDataApi;
import io.github.brckjr.ppmp.api.marketdata.dto.FxRateDto;
import io.github.brckjr.ppmp.api.marketdata.dto.FxRateImportRequestDto;
import io.github.brckjr.ppmp.api.marketdata.dto.ImportResultDto;
import io.github.brckjr.ppmp.api.marketdata.dto.MarketDataStatusDto;
import io.github.brckjr.ppmp.api.marketdata.dto.SyncResultDto;
import io.github.brckjr.ppmp.app.auth.CurrentUser;
import io.github.brckjr.ppmp.app.marketdata.mapper.MarketDataDtoMapper;
import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.domain.service.auth.AccessDeniedException;
import io.github.brckjr.ppmp.domain.service.fx.FxService;
import io.github.brckjr.ppmp.domain.service.marketdata.MarketDataProvider;
import io.github.brckjr.ppmp.domain.service.marketdata.MarketDataSyncService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.ForbiddenException;

import java.time.LocalDate;
import java.util.List;

@ApplicationScoped
public class MarketDataApp implements MarketDataApi {

  private final FxService fxService;
  private final MarketDataSyncService syncService;
  private final MarketDataProvider provider;
  private final MarketDataDtoMapper mapper;
  private final CurrentUser currentUser;

  @Inject
  public MarketDataApp(
    FxService fxService,
    MarketDataSyncService syncService,
    MarketDataProvider provider,
    MarketDataDtoMapper mapper,
    CurrentUser currentUser
  ) {
    this.fxService = fxService;
    this.syncService = syncService;
    this.provider = provider;
    this.mapper = mapper;
    this.currentUser = currentUser;
  }

  @Override
  public MarketDataStatusDto getStatus() {
    return new MarketDataStatusDto(provider.name(), provider.isEnabled());
  }

  @Override
  public List<FxRateDto> getFxRates(Currency base, Currency quote, LocalDate from, LocalDate to) {
    if (base == null || quote == null) {
      throw new BadRequestException("Query parameters 'base' and 'quote' are required");
    }
    try {
      return fxService.getRates(base, quote, from, to).stream().map(mapper::toDto).toList();
    } catch (IllegalArgumentException ex) {
      throw new BadRequestException(ex.getMessage(), ex);
    }
  }

  @Override
  public List<FxRateDto> getLatestFxRates() {
    return fxService.getLatestRates().stream().map(mapper::toDto).toList();
  }

  @Override
  public ImportResultDto importFxRates(FxRateImportRequestDto request) {
    try {
      var rates = request.rates().stream().map(rate -> mapper.toDomain(rate, request.source())).toList();
      return mapper.toDto(fxService.importRates(currentUser.actor(), rates));
    } catch (AccessDeniedException ex) {
      throw new ForbiddenException(ex.getMessage(), ex);
    } catch (IllegalArgumentException | NullPointerException ex) {
      throw new BadRequestException(ex.getMessage(), ex);
    }
  }

  @Override
  public SyncResultDto sync() {
    try {
      return mapper.toDto(syncService.sync(currentUser.actor()));
    } catch (AccessDeniedException ex) {
      throw new ForbiddenException(ex.getMessage(), ex);
    }
  }
}
