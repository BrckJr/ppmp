import type { Currency } from "../api/generated/types.gen";

/** Currencies as the backend names them; YEN is the ISO code JPY. */
export const CURRENCIES: Currency[] = ["EUR", "USD", "GBP", "CHF", "YEN"];

/** ISO 4217 code for Intl formatting. */
export function isoCurrency(currency: string | undefined, fallback = "EUR"): string {
  if (!currency) return fallback;
  return currency === "YEN" ? "JPY" : currency;
}

export function currencyLabel(currency: string): string {
  return isoCurrency(currency);
}
