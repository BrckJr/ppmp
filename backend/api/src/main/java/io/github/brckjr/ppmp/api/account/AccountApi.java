package io.github.brckjr.ppmp.api.account;

import io.github.brckjr.ppmp.api.account.dto.AccountDto;
import jakarta.validation.Valid;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import java.util.List;
import java.util.UUID;

@Path("/accounts")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@Tag(name = "Accounts", description = "Bank, brokerage and other accounts of the current user")
public interface AccountApi {

  @GET
  @Path("")
  @Operation(summary = "List accounts", description = "Active accounts first, then archived ones, each sorted by name")
  @APIResponse(responseCode = "200", description = "Success")
  List<AccountDto> getAccounts();

  @POST
  @Path("")
  @Operation(summary = "Create account", description = "Creates an account; names are unique per user")
  @APIResponse(responseCode = "200", description = "Created", content = @Content(schema = @Schema(implementation = AccountDto.class)))
  @APIResponse(responseCode = "400", description = "Invalid payload or name already in use")
  AccountDto createAccount(@Valid AccountDto account);

  @PUT
  @Path("/{id}")
  @Operation(summary = "Update account", description = "Renames, re-classifies or (un)archives an account; the currency cannot change")
  @APIResponse(responseCode = "200", description = "Updated", content = @Content(schema = @Schema(implementation = AccountDto.class)))
  @APIResponse(responseCode = "400", description = "Invalid payload or name already in use")
  @APIResponse(responseCode = "404", description = "Account not found")
  AccountDto updateAccount(@PathParam("id") UUID id, @Valid AccountDto account);

  @DELETE
  @Path("/{id}")
  @Operation(summary = "Delete account", description = "Only accounts without transactions can be deleted; archive the others")
  @APIResponse(responseCode = "204", description = "Deleted")
  @APIResponse(responseCode = "404", description = "Account not found")
  @APIResponse(responseCode = "409", description = "The account still has transactions")
  void deleteAccount(@PathParam("id") UUID id);
}
