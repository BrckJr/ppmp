package io.github.brckjr.ppmp.persistence.entity;

import io.github.brckjr.ppmp.common.enums.AccountType;
import io.github.brckjr.ppmp.common.enums.Currency;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

@Entity
@Table(name = "account", schema = "ppmp")
public class AccountEntity extends BaseEntity {

  @NotNull
  @Column(name = "user_uuid", nullable = false, updatable = false)
  private UUID userId;

  @NotNull
  @Size(max = 100)
  @Column(name = "name", nullable = false, length = 100)
  private String name;

  @NotNull
  @Enumerated(EnumType.STRING)
  @Column(name = "account_type", nullable = false, length = 30)
  private AccountType type;

  @Size(max = 100)
  @Column(name = "institution", length = 100)
  private String institution;

  @NotNull
  @Enumerated(EnumType.STRING)
  @Column(name = "currency", nullable = false, length = 3, updatable = false)
  private Currency currency;

  @Column(name = "archived", nullable = false)
  private boolean archived;

  public UUID getUserId() {
    return userId;
  }

  public void setUserId(UUID userId) {
    this.userId = userId;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public AccountType getType() {
    return type;
  }

  public void setType(AccountType type) {
    this.type = type;
  }

  public String getInstitution() {
    return institution;
  }

  public void setInstitution(String institution) {
    this.institution = institution;
  }

  public Currency getCurrency() {
    return currency;
  }

  public void setCurrency(Currency currency) {
    this.currency = currency;
  }

  public boolean isArchived() {
    return archived;
  }

  public void setArchived(boolean archived) {
    this.archived = archived;
  }
}
