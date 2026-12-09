package io.github.brckjr.ppmp.app.instrument;

import io.github.brckjr.ppmp.api.instrument.InstrumentApi;
import io.github.brckjr.ppmp.api.instrument.dto.InstrumentDto;
import io.github.brckjr.ppmp.api.instrument.dto.InstrumentPriceDto;
import io.github.brckjr.ppmp.api.instrument.dto.PriceImportRequestDto;
import io.github.brckjr.ppmp.api.marketdata.dto.ImportResultDto;
import io.github.brckjr.ppmp.app.auth.CurrentUser;
import io.github.brckjr.ppmp.app.instrument.mapper.InstrumentDtoMapper;
import io.github.brckjr.ppmp.app.instrument.mapper.InstrumentPriceDtoMapper;
import io.github.brckjr.ppmp.app.marketdata.mapper.MarketDataDtoMapper;
import io.github.brckjr.ppmp.domain.service.auth.AccessDeniedException;
import io.github.brckjr.ppmp.domain.service.instrument.InstrumentPriceService;
import io.github.brckjr.ppmp.domain.service.instrument.InstrumentService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.NotFoundException;

import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@ApplicationScoped
public class InstrumentApp implements InstrumentApi {

  private final InstrumentService instrumentService;
  private final InstrumentPriceService priceService;
  private final InstrumentDtoMapper instrumentDtoMapper;
  private final InstrumentPriceDtoMapper priceDtoMapper;
  private final MarketDataDtoMapper marketDataDtoMapper;
  private final CurrentUser currentUser;

  @Inject
  public InstrumentApp(
    InstrumentService instrumentService,
    InstrumentPriceService priceService,
    InstrumentDtoMapper instrumentDtoMapper,
    InstrumentPriceDtoMapper priceDtoMapper,
    MarketDataDtoMapper marketDataDtoMapper,
    CurrentUser currentUser
  ) {
    this.instrumentService = instrumentService;
    this.priceService = priceService;
    this.instrumentDtoMapper = instrumentDtoMapper;
    this.priceDtoMapper = priceDtoMapper;
    this.marketDataDtoMapper = marketDataDtoMapper;
    this.currentUser = currentUser;
  }

  @Override
  public List<InstrumentDto> getAllInstruments(String query, String type, int limit, int offset) {
    return instrumentService.getAllInstruments(currentUser.id(), query, type, limit, offset).stream()
      .map(instrumentDtoMapper::toDto)
      .toList();
  }

  @Override
  public InstrumentDto getInstrumentById(UUID id) {
    return instrumentService.getInstrumentById(currentUser.id(), id)
      .map(instrumentDtoMapper::toDto)
      .orElseThrow(() -> new NotFoundException("Instrument not found: " + id));
  }

  @Override
  public InstrumentDto createInstrument(InstrumentDto newInstrument) {
    try {
      var actor = currentUser.actor();
      return instrumentDtoMapper.toDto(instrumentService.createInstrument(actor, instrumentDtoMapper.toDomain(newInstrument, actor.userId())));
    } catch (AccessDeniedException ex) {
      throw new ForbiddenException(ex.getMessage(), ex);
    } catch (IllegalArgumentException | NullPointerException ex) {
      throw new BadRequestException(ex.getMessage(), ex);
    }
  }

  @Override
  public List<InstrumentPriceDto> getInstrumentPrices(UUID id, LocalDate from, LocalDate to) {
    try {
      return priceService.getPrices(currentUser.id(), id, from, to)
        .orElseThrow(() -> new NotFoundException("Instrument not found: " + id))
        .stream()
        .map(priceDtoMapper::toDto)
        .toList();
    } catch (IllegalArgumentException ex) {
      throw new BadRequestException(ex.getMessage(), ex);
    }
  }

  @Override
  public InstrumentPriceDto getLatestInstrumentPrice(UUID id) {
    return priceService.getLatestPrice(currentUser.id(), id)
      .map(priceDtoMapper::toDto)
      .orElseThrow(() -> new NotFoundException("No price found for instrument: " + id));
  }

  @Override
  public ImportResultDto importInstrumentPrices(UUID id, PriceImportRequestDto request) {
    try {
      var quotes = request.prices().stream().map(marketDataDtoMapper::toDomain).toList();
      return marketDataDtoMapper.toDto(priceService.importPrices(currentUser.actor(), id, quotes, request.source()));
    } catch (NoSuchElementException ex) {
      throw new NotFoundException(ex.getMessage(), ex);
    } catch (AccessDeniedException ex) {
      throw new ForbiddenException(ex.getMessage(), ex);
    } catch (IllegalArgumentException | NullPointerException ex) {
      throw new BadRequestException(ex.getMessage(), ex);
    }
  }
}
