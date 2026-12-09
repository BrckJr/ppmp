package io.github.brckjr.ppmp.domain.model.account;

import io.github.brckjr.ppmp.common.enums.AccountType;
import io.github.brckjr.ppmp.common.enums.Currency;
import io.github.brckjr.ppmp.domain.model.BaseModel;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * A bank, brokerage, crypto or other account of one user. Transactions may be booked on an account; its currency is
 * the account's reference currency and cannot change once the account exists.
 */
public class Account extends BaseModel {

  static final int MAX_NAME_LENGTH = 100;
  static final int MAX_INSTITUTION_LENGTH = 100;

  private final UUID userId;
  private final Currency currency;
  private String name;
  private AccountType type;
  private String institution;
  private boolean archived;

  private Account(UUID userId, String name, AccountType type, String institution, Currency currency) {
    super();
    this.userId = userId;
    this.name = name;
    this.type = type;
    this.institution = institution;
    this.currency = currency;
    this.archived = false;
  }

  private Account(
      UUID id,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt,
      UUID userId,
      String name,
      AccountType type,
      String institution,
      Currency currency,
      boolean archived
  ) {
    super(id, createdAt, updatedAt);
    this.userId = userId;
    this.name = name;
    this.type = type;
    this.institution = institution;
    this.currency = currency;
    this.archived = archived;
  }

  public static Account create(UUID userId, String name, AccountType type, String institution, Currency currency) {
    Objects.requireNonNull(userId, "User id cannot be null");
    Objects.requireNonNull(currency, "Account currency cannot be null");
    return new Account(userId, normalizeName(name), requireType(type), normalizeInstitution(institution), currency);
  }

  public static Account reconstitute(
      UUID id,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt,
      UUID userId,
      String name,
      AccountType type,
      String institution,
      Currency currency,
      boolean archived
  ) {
    return new Account(id, createdAt, updatedAt, userId, name, type, institution, currency, archived);
  }

  // --- Domain Behaviors ---

  /** Changes the descriptive data; archived accounts stay visible but accept no new transactions. */
  public void update(String name, AccountType type, String institution, boolean archived) {
    this.name = normalizeName(name);
    this.type = requireType(type);
    this.institution = normalizeInstitution(institution);
    this.archived = archived;
    touch();
  }

  public boolean isOwnedBy(UUID candidateUserId) {
    return userId.equals(candidateUserId);
  }

  private static String normalizeName(String name) {
    String normalized = name == null ? "" : name.trim();
    if (normalized.isEmpty()) {
      throw new IllegalArgumentException("Account name is required");
    }
    if (normalized.length() > MAX_NAME_LENGTH) {
      throw new IllegalArgumentException("Account name cannot exceed " + MAX_NAME_LENGTH + " characters");
    }
    return normalized;
  }

  private static String normalizeInstitution(String institution) {
    String normalized = institution == null || institution.isBlank() ? null : institution.trim();
    if (normalized != null && normalized.length() > MAX_INSTITUTION_LENGTH) {
      throw new IllegalArgumentException("Institution cannot exceed " + MAX_INSTITUTION_LENGTH + " characters");
    }
    return normalized;
  }

  private static AccountType requireType(AccountType type) {
    return Objects.requireNonNull(type, "Account type cannot be null");
  }

  // --- Getters ---

  public UUID getUserId() {
    return userId;
  }

  public String getName() {
    return name;
  }

  public AccountType getType() {
    return type;
  }

  public Optional<String> getInstitution() {
    return Optional.ofNullable(institution);
  }

  public Currency getCurrency() {
    return currency;
  }

  public boolean isArchived() {
    return archived;
  }
}
