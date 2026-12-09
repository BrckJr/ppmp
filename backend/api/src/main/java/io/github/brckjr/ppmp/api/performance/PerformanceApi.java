package io.github.brckjr.ppmp.api.performance;

import io.github.brckjr.ppmp.api.performance.dto.PerformanceDto;
import io.github.brckjr.ppmp.common.enums.ReferenceIndex;
import io.github.brckjr.ppmp.common.enums.TimeRange;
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

@Path("/performance")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@Tag(name = "Performance", description = "Time-weighted performance of the current user's portfolio")
public interface PerformanceApi {

    @GET
    @Path("/")
    @Operation(summary = "Get performance", description = "Equity curve vs benchmark, drawdowns and rolling volatility in the base currency")
    @APIResponse(responseCode = "200", description = "Success")
    PerformanceDto getPerformance(
        @QueryParam("range") @DefaultValue("ONE_Y") @Parameter(description = "Time range") TimeRange range,
        @QueryParam("benchmark") @DefaultValue("SP_500") @Parameter(description = "Benchmark") ReferenceIndex benchmark
    );
}
