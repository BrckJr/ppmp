package io.github.brckjr.ppmp.api.account.dto;

import io.github.brckjr.ppmp.common.annotation.Required;
import io.github.brckjr.ppmp.common.enums.AccountType;
import io.github.brckjr.ppmp.common.enums.Currency;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

import java.util.UUID;

public record AccountDto(
  UUID id,
  @Required @NotBlank @Size(max = 100) String name,
  @Required AccountType type,
  @Size(max = 100) String institution,
  @Schema(description = "Reference currency of the account; required on create and cannot be changed afterwards")
  Currency currency,
  @Schema(description = "Archived accounts stay visible but accept no new transactions")
  Boolean archived
) {
}
