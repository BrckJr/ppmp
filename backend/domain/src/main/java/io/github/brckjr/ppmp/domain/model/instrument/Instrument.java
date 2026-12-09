package io.github.brckjr.ppmp.domain.model.instrument;

import io.github.brckjr.ppmp.domain.model.BaseModel;
import io.github.brckjr.ppmp.domain.model.shared.Actor;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public class Instrument extends BaseModel {

  public static final int MAX_TICKER_LENGTH = 20;

  private final String name;
  private final String ticker;
  private final String currency;
  private final String isin;
  private final String exchange;
  private final String country;
  private final String region;
  private final String sector;
  private final String type;
  // null = global (shared master data, maintained by admins); otherwise only visible to this user
  private final UUID ownerUserId;


  private Instrument(
      String name, //
      String ticker, //
      String currency, //
      String isin, //
      String exchange, //
      String country, //
      String region, //
      String sector, //
      String type, //
      UUID ownerUserId //
  ) {
    super();
    this.ownerUserId = ownerUserId;
    this.currency = currency;
    this.name = name;
    this.ticker = ticker;
    this.isin = isin;
    this.exchange = exchange;
    this.country = country;
    this.region = region;
    this.sector = sector;
    this.type = type;
  }

  /** Creates a global instrument (shared master data). */
  public static Instrument create(
      String name, //
      String ticker, //
      String currency, //
      String isin, //
      String exchange, //
      String country, //
      String region, //
      String sector, //
      String type //
  ) {
    return create(name, ticker, currency, isin, exchange, country, region, sector, type, null);
  }

  /** Creates an instrument; with an owner it is private to that user, without one it is global. */
  public static Instrument create(
      String name, //
      String ticker, //
      String currency, //
      String isin, //
      String exchange, //
      String country, //
      String region, //
      String sector, //
      String type, //
      UUID ownerUserId //
  ) {
    Objects.requireNonNull(currency, "Instrument currency cannot be null");
    if (ticker == null || ticker.isBlank()) {
      throw new IllegalArgumentException("Instrument ticker is required");
    }
    if (type == null || type.isBlank()) {
      throw new IllegalArgumentException("Instrument type is required");
    }
    ticker = ticker.trim().toUpperCase();
    currency = currency.trim().toUpperCase();
    isin = isin == null || isin.isBlank() ? null : isin.trim().toUpperCase();
    requireMaxLength("ticker", ticker, MAX_TICKER_LENGTH);
    requireMaxLength("currency", currency, 3);
    requireMaxLength("isin", isin, 12);
    requireMaxLength("name", name, 100);
    requireMaxLength("type", type, 100);
    requireMaxLength("exchange", exchange, 100);
    requireMaxLength("country", country, 40);
    requireMaxLength("region", region, 40);
    requireMaxLength("sector", sector, 40);
    return new Instrument(name, ticker, currency, isin, exchange, country, region, sector, type, ownerUserId);
  }

  private static void requireMaxLength(String field, String value, int max) {
    if (value != null && value.length() > max) {
      throw new IllegalArgumentException("Instrument " + field + " cannot exceed " + max + " characters");
    }
  }

  public static Instrument reconstitute(
      String name, //
      String ticker, //
      String currency, //
      String isin, //
      String exchange, //
      String country, //
      String region, //
      String sector, //
      String type //
  ) {
    return new Instrument(name, ticker, currency, isin, exchange, country, region, sector, type, null);
  }

  public static Instrument reconstitute(
      UUID id,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt,
      String name,
      String ticker,
      String currency,
      String isin,
      String exchange,
      String country,
      String region,
      String sector,
      String type,
      UUID ownerUserId
  ) {
    return new Instrument(id, createdAt, updatedAt, name, ticker, currency, isin, exchange, country, region, sector, type, ownerUserId);
  }

  private Instrument(
      UUID id,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt,
      String name,
      String ticker,
      String currency,
      String isin,
      String exchange,
      String country,
      String region,
      String sector,
      String type,
      UUID ownerUserId
  ) {
    super(id, createdAt, updatedAt);
    this.ownerUserId = ownerUserId;
    this.currency = currency;
    this.name = name;
    this.ticker = ticker;
    this.isin = isin;
    this.exchange = exchange;
    this.country = country;
    this.region = region;
    this.sector = sector;
    this.type = type;
  }


  // --- Domain Behaviors ---

  public boolean isGlobal() {
    return ownerUserId == null;
  }

  /** Global instruments are visible to everyone, private ones only to their owner. */
  public boolean isVisibleTo(UUID userId) {
    return ownerUserId == null || ownerUserId.equals(userId);
  }

  /** Global instruments (and their prices) are maintained by admins, private ones by their owner. */
  public boolean isMaintainableBy(Actor actor) {
    return isGlobal() ? actor.isAdmin() : ownerUserId.equals(actor.userId());
  }

  // --- Getters ---
  public String getCurrency() {
    return currency;
  }

  public Optional<String> getName() {
    return Optional.ofNullable(name);
  }

  public Optional<String> getTicker() {
    return Optional.ofNullable(ticker);
  }

  public Optional<String> getIsin() {
    return Optional.ofNullable(isin);
  }

  public Optional<String> getExchange() {
    return Optional.ofNullable(exchange);
  }

  public Optional<String> getCountry() {
    return Optional.ofNullable(country);
  }

  public Optional<String> getRegion() {
    return Optional.ofNullable(region);
  }

  public Optional<String> getSector() {
    return Optional.ofNullable(sector);
  }

  public Optional<String> getType() {
    return Optional.ofNullable(type);
  }

  public Optional<UUID> getOwnerUserId() {
    return Optional.ofNullable(ownerUserId);
  }


}
