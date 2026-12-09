import { useEffect, useState } from "react";
import { useQueries, useQuery, useQueryClient } from "@tanstack/react-query";
import { FileUp, RefreshCw, Search } from "lucide-react";
import { PageHeader } from "../components/PageHeader";
import { NewInstrumentDialog } from "../components/NewInstrumentDialog";
import { CsvImportDialog } from "../components/CsvImportDialog";
import { Badge } from "../components/ui/badge";
import { Button } from "../components/ui/button";
import { Input } from "../components/ui/input";
import {
  getApiInstruments,
  getApiInstrumentsByIdPricesLatest,
  getApiMarketDataFxRatesLatest,
  getApiMarketDataStatus,
  postApiInstrumentsByIdPricesImport,
  postApiMarketDataFxRatesImport,
  postApiMarketDataSync,
} from "../api/generated";
import type { FxRateDto, ImportResultDto, InstrumentDto, PriceQuoteDto, SyncResultDto } from "../api/generated/types.gen";
import { useAuth } from "../lib/auth";
import { parseFxCsv, parsePriceCsv } from "../lib/csv";
import { apiErrorMessage } from "../lib/api-errors";

const PRICE_EXAMPLE = "date,open,high,low,close,volume\n2026-03-02,101.20,102.00,100.80,101.50,12000\n2026-03-03,,,,102.25,\n\nOnly date and close are required. ';' with decimal comma works too.";
const FX_EXAMPLE = "date,base,quote,rate\n2026-03-02,EUR,USD,1.0812\n2026-03-02,EUR,CHF,0.9475";

export default function MarketDataPage() {
  const { user } = useAuth();
  const isAdmin = user?.role === "ADMIN";
  const queryClient = useQueryClient();
  const [search, setSearch] = useState("");
  const [notice, setNotice] = useState<string | null>(null);

  useEffect(() => {
    document.title = "Market Data — Meridian";
  }, []);

  const instruments = useQuery({
    queryKey: ["instruments", search],
    queryFn: async () => (await getApiInstruments({ query: { q: search || undefined, limit: 200 }, throwOnError: true })).data,
  });
  const latestPrices = useQueries({
    queries: (instruments.data ?? []).map((instrument) => ({
      queryKey: ["latestPrice", instrument.id],
      // 404 = no price stored yet
      queryFn: async () => (await getApiInstrumentsByIdPricesLatest({ path: { id: instrument.id! } })).data ?? null,
    })),
  });
  const fxRates = useQuery({
    queryKey: ["fxRatesLatest"],
    queryFn: async () => (await getApiMarketDataFxRatesLatest({ throwOnError: true })).data,
  });
  const status = useQuery({
    queryKey: ["marketDataStatus"],
    queryFn: async () => (await getApiMarketDataStatus({ throwOnError: true })).data,
  });

  function announce(message: string) {
    setNotice(message);
  }

  async function importPrices(instrument: InstrumentDto, rows: PriceQuoteDto[]): Promise<ImportResultDto> {
    const { data } = await postApiInstrumentsByIdPricesImport({ path: { id: instrument.id! }, body: { source: "csv", prices: rows }, throwOnError: true });
    return data;
  }

  async function importFx(rows: FxRateDto[]): Promise<ImportResultDto> {
    const { data } = await postApiMarketDataFxRatesImport({ body: { source: "csv", rates: rows }, throwOnError: true });
    return data;
  }

  return (
    <div className="mx-auto max-w-7xl space-y-6">
      <PageHeader
        title="Market Data"
        subtitle="Instruments, their prices and FX rates used to value your portfolio"
        actions={
          <NewInstrumentDialog
            isAdmin={isAdmin}
            onCreate={(created) => {
              announce(`Instrument ${created.ticker} created.`);
              void queryClient.invalidateQueries({ queryKey: ["instruments"] });
            }}
          />
        }
      />

      {notice && (
        <div className="flex items-center justify-between rounded-lg border bg-card px-4 py-2 text-sm">
          <span>{notice}</span>
          <button className="text-muted-foreground hover:text-foreground" onClick={() => setNotice(null)} aria-label="Dismiss">✕</button>
        </div>
      )}

      <section className="rounded-lg border bg-card">
        <div className="flex flex-wrap items-center justify-between gap-3 border-b p-4">
          <div>
            <h2 className="font-display text-base font-semibold">Instruments</h2>
            <p className="text-xs text-muted-foreground">Shared instruments are maintained by administrators; private ones only by you.</p>
          </div>
          <div className="relative w-64">
            <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground" />
            <Input className="pl-8" placeholder="Search ticker, name, ISIN" value={search} onChange={(e) => setSearch(e.target.value)} />
          </div>
        </div>
        {instruments.isError ? (
          <p className="p-4 text-sm text-destructive">Failed to load instruments: {apiErrorMessage(instruments.error, "unknown error")}</p>
        ) : instruments.isLoading ? (
          <p className="p-4 text-sm text-muted-foreground">Loading…</p>
        ) : (instruments.data ?? []).length === 0 ? (
          <p className="p-4 text-sm text-muted-foreground">No instruments found. Create one to record transactions and import its prices.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="bg-muted/40 text-left text-xs uppercase text-muted-foreground">
                <tr>
                  <th className="px-4 py-2">Ticker</th>
                  <th className="px-4 py-2">Name</th>
                  <th className="px-4 py-2">Type</th>
                  <th className="px-4 py-2">Scope</th>
                  <th className="px-4 py-2 text-right">Latest close</th>
                  <th className="px-4 py-2">Date</th>
                  <th className="px-4 py-2" />
                </tr>
              </thead>
              <tbody>
                {(instruments.data ?? []).map((instrument, index) => {
                  const latest = latestPrices[index]?.data;
                  const canMaintain = !instrument.shared || isAdmin;
                  return (
                    <tr key={instrument.id} className="border-t">
                      <td className="px-4 py-2 font-medium">{instrument.ticker}</td>
                      <td className="px-4 py-2">{instrument.name ?? "—"}</td>
                      <td className="px-4 py-2 text-muted-foreground">{instrument.type}</td>
                      <td className="px-4 py-2">
                        <Badge variant={instrument.shared ? "secondary" : "outline"}>{instrument.shared ? "Shared" : "Private"}</Badge>
                      </td>
                      <td className="px-4 py-2 text-right tabular-nums">
                        {latest ? `${latest.close.toLocaleString("en-US", { maximumFractionDigits: 6 })} ${instrument.currency}` : "—"}
                      </td>
                      <td className="px-4 py-2 text-muted-foreground">{latest?.priceDate ?? "no price yet"}</td>
                      <td className="px-4 py-2 text-right">
                        {canMaintain && (
                          <CsvImportDialog<PriceQuoteDto>
                            trigger={(open) => (
                              <Button size="sm" variant="ghost" onClick={open}>
                                <FileUp className="mr-1 h-4 w-4" />
                                Import prices
                              </Button>
                            )}
                            title={`Import prices — ${instrument.ticker}`}
                            description={`Daily prices in ${instrument.currency}. An existing price for the same day is replaced.`}
                            example={PRICE_EXAMPLE}
                            parse={parsePriceCsv}
                            submit={(rows) => importPrices(instrument, rows)}
                            onImported={(result) => {
                              announce(`${instrument.ticker}: ${result.created} prices added, ${result.updated} replaced.`);
                              void queryClient.invalidateQueries({ queryKey: ["latestPrice", instrument.id] });
                            }}
                          />
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <div className="grid gap-6 lg:grid-cols-3">
        <section className="rounded-lg border bg-card lg:col-span-2">
          <div className="flex items-center justify-between border-b p-4">
            <div>
              <h2 className="font-display text-base font-semibold">FX rates</h2>
              <p className="text-xs text-muted-foreground">Latest stored rate per currency pair (1 base = rate quote).</p>
            </div>
            {isAdmin && (
              <CsvImportDialog<FxRateDto>
                trigger={(open) => (
                  <Button size="sm" variant="outline" onClick={open}>
                    <FileUp className="mr-1 h-4 w-4" />
                    Import FX rates
                  </Button>
                )}
                title="Import FX rates"
                description="Daily rates; an existing rate for the same pair and day is replaced."
                example={FX_EXAMPLE}
                parse={parseFxCsv}
                submit={importFx}
                onImported={(result) => {
                  announce(`FX rates: ${result.created} added, ${result.updated} replaced.`);
                  void queryClient.invalidateQueries({ queryKey: ["fxRatesLatest"] });
                }}
              />
            )}
          </div>
          {fxRates.isError ? (
            <p className="p-4 text-sm text-destructive">Failed to load FX rates.</p>
          ) : (fxRates.data ?? []).length === 0 ? (
            <p className="p-4 text-sm text-muted-foreground">
              No FX rates stored yet. {isAdmin ? "Import them as CSV." : "An administrator has to import them."} Without them, holdings in foreign currencies cannot be converted.
            </p>
          ) : (
            <table className="w-full text-sm">
              <thead className="bg-muted/40 text-left text-xs uppercase text-muted-foreground">
                <tr>
                  <th className="px-4 py-2">Pair</th>
                  <th className="px-4 py-2 text-right">Rate</th>
                  <th className="px-4 py-2">Date</th>
                  <th className="px-4 py-2">Source</th>
                </tr>
              </thead>
              <tbody>
                {(fxRates.data ?? []).map((rate) => (
                  <tr key={`${rate.baseCurrency}/${rate.quoteCurrency}`} className="border-t">
                    <td className="px-4 py-2 font-medium">{rate.baseCurrency}/{rate.quoteCurrency}</td>
                    <td className="px-4 py-2 text-right tabular-nums">{rate.rate}</td>
                    <td className="px-4 py-2 text-muted-foreground">{rate.rateDate}</td>
                    <td className="px-4 py-2 text-muted-foreground">{rate.source ?? "—"}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </section>

        <ProviderCard isAdmin={isAdmin} provider={status.data?.provider} enabled={status.data?.providerEnabled} onSynced={(result) => {
          announce(result.providerEnabled
            ? `Sync finished: ${result.prices.created + result.prices.updated} prices, ${result.fxRates.created + result.fxRates.updated} FX rates${result.errors.length ? `, ${result.errors.length} errors` : ""}.`
            : result.errors[0] ?? "No provider configured.");
          void queryClient.invalidateQueries();
        }} />
      </div>
    </div>
  );
}

function ProviderCard({ isAdmin, provider, enabled, onSynced }: { isAdmin: boolean; provider?: string; enabled?: boolean; onSynced: (result: SyncResultDto) => void }) {
  const [syncing, setSyncing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function sync() {
    setSyncing(true);
    setError(null);
    try {
      const { data } = await postApiMarketDataSync({ throwOnError: true });
      onSynced(data);
    } catch (err) {
      setError(apiErrorMessage(err, "The sync failed."));
    } finally {
      setSyncing(false);
    }
  }

  return (
    <section className="rounded-lg border bg-card p-4">
      <h2 className="font-display text-base font-semibold">Market data provider</h2>
      <p className="mt-2 text-sm">
        {enabled === undefined ? "…" : enabled ? <>Connected: <span className="font-medium">{provider}</span></> : "No provider configured."}
      </p>
      <p className="mt-1 text-xs text-muted-foreground">
        {enabled
          ? "Prices of shared instruments and FX rates can be pulled automatically."
          : "Prices and FX rates are maintained via CSV import until a provider adapter is configured."}
      </p>
      {isAdmin && (
        <Button className="mt-4" size="sm" variant="outline" onClick={() => void sync()} disabled={syncing || !enabled}>
          <RefreshCw className={`mr-1 h-4 w-4 ${syncing ? "animate-spin" : ""}`} />
          {syncing ? "Syncing…" : "Sync now"}
        </Button>
      )}
      {error && <p className="mt-2 text-sm text-destructive">{error}</p>}
    </section>
  );
}
