import type { Currency, FxRateDto, PriceQuoteDto } from "../api/generated/types.gen";

/**
 * Minimal CSV parsing for market data imports. The first line must be a header. Separators "," and ";" are
 * supported; with ";" a decimal comma ("101,5") is accepted as well (typical for European exports).
 * Rows are validated here only for shape — the backend validates all values again before storing anything.
 */
export interface CsvParseResult<T> {
  rows: T[];
  errors: string[];
}

const CURRENCIES: readonly Currency[] = ["EUR", "USD", "YEN", "GBP", "CHF"];
const MAX_ERRORS = 10;

const PRICE_COLUMNS: Record<string, keyof PriceQuoteDto> = {
  date: "date",
  open: "open",
  high: "high",
  low: "low",
  close: "close",
  price: "close",
  "adj close": "adjClose",
  adjclose: "adjClose",
  adj_close: "adjClose",
  volume: "volume",
};

export function parsePriceCsv(text: string): CsvParseResult<PriceQuoteDto> {
  const table = splitTable(text);
  if (!table) return { rows: [], errors: ["The file is empty"] };
  const { header, lines, decimalComma } = table;
  const columns = header.map((name) => PRICE_COLUMNS[name]);
  if (!columns.includes("date") || !columns.includes("close")) {
    return { rows: [], errors: ['The header needs at least the columns "date" and "close"'] };
  }

  const rows: PriceQuoteDto[] = [];
  const errors: string[] = [];
  lines.forEach(({ cells, lineNumber }) => {
    const row: Partial<PriceQuoteDto> = {};
    let rowError: string | null = null;
    cells.forEach((cell, index) => {
      const column = columns[index];
      if (!column || cell === "") return;
      if (column === "date") {
        const date = parseDate(cell);
        if (!date) rowError = `invalid date "${cell}"`;
        else row.date = date;
        return;
      }
      const value = parseNumber(cell, decimalComma);
      if (value === null) rowError = `invalid number "${cell}" in column ${header[index]}`;
      else row[column] = column === "volume" ? Math.round(value) : value;
    });
    if (!rowError && (!row.date || row.close === undefined)) rowError = "date and close are required";
    if (rowError) addError(errors, lineNumber, rowError);
    else rows.push(row as PriceQuoteDto);
  });
  return { rows, errors };
}

/** Columns: date, base, quote, rate (e.g. "2026-03-02,EUR,USD,1.0812"). */
export function parseFxCsv(text: string): CsvParseResult<FxRateDto> {
  const table = splitTable(text);
  if (!table) return { rows: [], errors: ["The file is empty"] };
  const { header, lines, decimalComma } = table;
  const index = (name: string) => header.indexOf(name);
  const [dateCol, baseCol, quoteCol, rateCol] = [index("date"), index("base"), index("quote"), index("rate")];
  if ([dateCol, baseCol, quoteCol, rateCol].includes(-1)) {
    return { rows: [], errors: ['The header needs the columns "date", "base", "quote" and "rate"'] };
  }

  const rows: FxRateDto[] = [];
  const errors: string[] = [];
  lines.forEach(({ cells, lineNumber }) => {
    const date = parseDate(cells[dateCol] ?? "");
    const base = parseCurrency(cells[baseCol] ?? "");
    const quote = parseCurrency(cells[quoteCol] ?? "");
    const rate = parseNumber(cells[rateCol] ?? "", decimalComma);
    if (!date) addError(errors, lineNumber, `invalid date "${cells[dateCol] ?? ""}"`);
    else if (!base || !quote) addError(errors, lineNumber, `unsupported currency (supported: ${CURRENCIES.join(", ")}, JPY)`);
    else if (base === quote) addError(errors, lineNumber, "base and quote currency must differ");
    else if (rate === null || rate <= 0) addError(errors, lineNumber, "rate must be a positive number");
    else rows.push({ baseCurrency: base, quoteCurrency: quote, rateDate: date, rate });
  });
  return { rows, errors };
}

function splitTable(text: string) {
  const rawLines = text.replace(/^\uFEFF/, "").split(/\r?\n/);
  const nonEmpty = rawLines.map((line, i) => ({ line: line.trim(), lineNumber: i + 1 })).filter(({ line }) => line !== "");
  if (nonEmpty.length === 0) return null;
  const separator = nonEmpty[0].line.includes(";") ? ";" : ",";
  const split = (line: string) => line.split(separator).map((cell) => cell.trim().replace(/^"(.*)"$/, "$1").trim());
  return {
    header: split(nonEmpty[0].line).map((name) => name.toLowerCase()),
    lines: nonEmpty.slice(1).map(({ line, lineNumber }) => ({ cells: split(line), lineNumber })),
    decimalComma: separator === ";",
  };
}

/** Accepts ISO dates (2026-03-02) and German-style dates (02.03.2026). */
function parseDate(value: string): string | null {
  const iso = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value);
  const german = /^(\d{1,2})\.(\d{1,2})\.(\d{4})$/.exec(value);
  const [year, month, day] = iso
    ? [iso[1], iso[2], iso[3]]
    : german
      ? [german[3], german[2].padStart(2, "0"), german[1].padStart(2, "0")]
      : [];
  if (!year) return null;
  const date = new Date(`${year}-${month}-${day}T00:00:00Z`);
  return Number.isNaN(date.getTime()) || date.toISOString().slice(0, 10) !== `${year}-${month}-${day}` ? null : `${year}-${month}-${day}`;
}

function parseNumber(value: string, decimalComma: boolean): number | null {
  const normalized = decimalComma ? value.replace(/\./g, "").replace(",", ".") : value.replace(/,/g, "");
  if (!/^-?\d+(\.\d+)?$/.test(normalized)) return null;
  return Number(normalized);
}

function parseCurrency(value: string): Currency | null {
  const code = value.trim().toUpperCase();
  if (code === "JPY") return "YEN";
  return (CURRENCIES as readonly string[]).includes(code) ? (code as Currency) : null;
}

function addError(errors: string[], lineNumber: number, message: string) {
  if (errors.length < MAX_ERRORS) errors.push(`Line ${lineNumber}: ${message}`);
  else if (errors.length === MAX_ERRORS) errors.push("… further errors omitted");
}
