import { isoCurrency } from "./currency";

/** Amounts arrive as numbers in the given backend currency ("YEN" is formatted as JPY). */
export function formatCurrency(n: number, currency = "EUR") {
  return new Intl.NumberFormat("en-US", { style: "currency", currency: isoCurrency(currency), maximumFractionDigits: 0 }).format(n);
}

export function formatCurrencyPrecise(n: number, currency = "EUR") {
  return new Intl.NumberFormat("en-US", { style: "currency", currency: isoCurrency(currency), maximumFractionDigits: 2 }).format(n);
}

/** Compact axis label, e.g. "€12k". */
export function formatCurrencyCompact(n: number, currency = "EUR") {
  return new Intl.NumberFormat("en-US", { style: "currency", currency: isoCurrency(currency), notation: "compact", maximumFractionDigits: 1 }).format(n);
}

export function formatPercent(n: number, digits = 2) {
  return `${n >= 0 ? "+" : ""}${n.toFixed(digits)}%`;
}

/** "EMERGING_MARKETS" → "Emerging markets", "ETFS" → "ETFs". */
export function enumLabel(value: string | undefined | null) {
  if (!value) return "—";
  if (value === "ETFS") return "ETFs";
  const words = value.toLowerCase().split("_");
  return words.map((word, i) => (i === 0 ? word.charAt(0).toUpperCase() + word.slice(1) : word)).join(" ");
}
