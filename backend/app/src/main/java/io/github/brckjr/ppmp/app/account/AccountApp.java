package io.github.brckjr.ppmp.app.account;

import io.github.brckjr.ppmp.api.account.AccountApi;
import io.github.brckjr.ppmp.api.account.dto.AccountDto;
import io.github.brckjr.ppmp.app.account.mapper.AccountDtoMapper;
import io.github.brckjr.ppmp.app.auth.CurrentUser;
import io.github.brckjr.ppmp.domain.service.account.AccountService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.ClientErrorException;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.core.Response;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@ApplicationScoped
public class AccountApp implements AccountApi {

  private final AccountService service;
  private final AccountDtoMapper mapper;
  private final CurrentUser currentUser;

  @Inject
  public AccountApp(AccountService service, AccountDtoMapper mapper, CurrentUser currentUser) {
    this.service = service;
    this.mapper = mapper;
    this.currentUser = currentUser;
  }

  @Override
  public List<AccountDto> getAccounts() {
    return service.getAccounts(currentUser.id()).stream().map(mapper::toDto).toList();
  }

  @Override
  public AccountDto createAccount(AccountDto account) {
    if (account.currency() == null) {
      throw new BadRequestException("Account currency is required");
    }
    try {
      return mapper.toDto(service.createAccount(currentUser.id(), account.name(), account.type(), account.institution(), account.currency()));
    } catch (IllegalArgumentException | NullPointerException ex) {
      throw new BadRequestException(ex.getMessage(), ex);
    }
  }

  @Override
  public AccountDto updateAccount(UUID id, AccountDto account) {
    try {
      return mapper.toDto(service.updateAccount(currentUser.id(), id, account.name(), account.type(), account.institution(),
        Boolean.TRUE.equals(account.archived())));
    } catch (NoSuchElementException ex) {
      throw new NotFoundException(ex.getMessage(), ex);
    } catch (IllegalArgumentException | NullPointerException ex) {
      throw new BadRequestException(ex.getMessage(), ex);
    }
  }

  @Override
  public void deleteAccount(UUID id) {
    try {
      service.deleteAccount(currentUser.id(), id);
    } catch (NoSuchElementException ex) {
      throw new NotFoundException(ex.getMessage(), ex);
    } catch (IllegalStateException ex) {
      throw new ClientErrorException(ex.getMessage(), Response.Status.CONFLICT);
    }
  }
}
