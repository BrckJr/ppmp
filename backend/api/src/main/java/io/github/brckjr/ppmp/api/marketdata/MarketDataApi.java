package io.github.brckjr.ppmp.api.marketdata;

import io.github.brckjr.ppmp.api.marketdata.dto.FxRateDto;
import io.github.brckjr.ppmp.api.marketdata.dto.FxRateImportRequestDto;
import io.github.brckjr.ppmp.api.marketdata.dto.ImportResultDto;
import io.github.brckjr.ppmp.api.marketdata.dto.MarketDataStatusDto;
import io.github.brckjr.ppmp.api.marketdata.dto.SyncResultDto;
import io.github.brckjr.ppmp.common.enums.Currency;
import jakarta.validation.Valid;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.parameters.Parameter;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import java.time.LocalDate;
import java.util.List;

@Path("/market-data")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@Tag(name = "Market data", description = "FX rates and the market data provider")
public interface MarketDataApi {

  @GET
  @Path("/status")
  @Operation(summary = "Market data status", description = "Which market data provider is configured")
  @APIResponse(responseCode = "200", description = "Success")
  MarketDataStatusDto getStatus();

  @GET
  @Path("/fx-rates")
  @Operation(summary = "FX rate history", description = "Stored rates of one currency pair (1 base = rate quote), oldest first")
  @APIResponse(responseCode = "200", description = "Success")
  @APIResponse(responseCode = "400", description = "Missing currencies or invalid date range")
  List<FxRateDto> getFxRates(
    @QueryParam("base") @Parameter(description = "Base currency", required = true) Currency base,
    @QueryParam("quote") @Parameter(description = "Quote currency", required = true) Currency quote,
    @QueryParam("from") @Parameter(description = "Inclusive start date (ISO-8601)") LocalDate from,
    @QueryParam("to") @Parameter(description = "Inclusive end date (ISO-8601)") LocalDate to
  );

  @GET
  @Path("/fx-rates/latest")
  @Operation(summary = "Latest FX rates", description = "The most recent stored rate of every currency pair")
  @APIResponse(responseCode = "200", description = "Success")
  List<FxRateDto> getLatestFxRates();

  @POST
  @Path("/fx-rates/import")
  @Operation(summary = "Import FX rates", description = "Stores daily rates; an existing rate for the same pair and day is replaced. Administrators only.")
  @APIResponse(responseCode = "200", description = "Imported", content = @Content(schema = @Schema(implementation = ImportResultDto.class)))
  @APIResponse(responseCode = "400", description = "Invalid rows (all rows are validated before anything is stored)")
  @APIResponse(responseCode = "403", description = "Administrators only")
  ImportResultDto importFxRates(@Valid FxRateImportRequestDto request);

  @POST
  @Path("/sync")
  @Operation(summary = "Sync market data", description = "Pulls missing prices of shared instruments and FX rates from the configured provider. Administrators only.")
  @APIResponse(responseCode = "200", description = "Sync finished", content = @Content(schema = @Schema(implementation = SyncResultDto.class)))
  @APIResponse(responseCode = "403", description = "Administrators only")
  SyncResultDto sync();
}
