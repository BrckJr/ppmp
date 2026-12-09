package io.github.brckjr.ppmp.common.enums;

/** Kind of account a transaction is booked on. Later bank / broker connections attach to an account. */
public enum AccountType {
  BROKERAGE,
  BANK,
  SAVINGS,
  CRYPTO_WALLET,
  PENSION,
  OTHER
}
