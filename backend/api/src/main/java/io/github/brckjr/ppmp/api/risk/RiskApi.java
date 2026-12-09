package io.github.brckjr.ppmp.api.risk;

import io.github.brckjr.ppmp.api.risk.dto.RiskMetricsDto;
import io.github.brckjr.ppmp.common.enums.ReferenceIndex;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.parameters.Parameter;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@Path("/risk")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@Tag(name = "Risk", description = "Risk profile of the current user's portfolio")
public interface RiskApi {

    @GET
    @Path("/")
    @Operation(summary = "Get risk metrics", description = "Volatility, Sharpe ratio, max drawdown, beta and historical VaR from daily returns")
    @APIResponse(responseCode = "200", description = "Success")
    RiskMetricsDto getRiskMetrics(
        @QueryParam("benchmark") @DefaultValue("SP_500") @Parameter(description = "Benchmark for beta") ReferenceIndex benchmark
    );
}
