import { Link, useParams } from "react-router";
import { useState, useEffect } from "react";
import { useQuery } from "@tanstack/react-query";
import { ArrowLeft } from "lucide-react";
import { LineChart, Line, ResponsiveContainer, XAxis, YAxis, Tooltip, CartesianGrid } from "recharts";
import { PageHeader } from "../components/PageHeader";
import { KpiCard } from "../components/KpiCard";
import { Badge } from "../components/ui/badge";
import { getApiHoldingsByTicker, getApiInstrumentsByIdPrices } from "../api/generated";
import type { HoldingDetailDto } from "../api/generated/types.gen";
import { enumLabel, formatCurrencyPrecise, formatPercent } from "../lib/format";

const RANGES = ["1M", "6M", "1Y", "5Y", "Max"] as const;
type Range = (typeof RANGES)[number];
const RANGE_MONTHS: Record<Range, number | null> = { "1M": 1, "6M": 6, "1Y": 12, "5Y": 60, Max: null };

function rangeStart(range: Range): string | undefined {
  const months = RANGE_MONTHS[range];
  if (months == null) return undefined;
  const date = new Date();
  date.setMonth(date.getMonth() - months);
  return date.toISOString().slice(0, 10);
}

function NotFound({ ticker }: { ticker?: string }) {
  return (
    <div className="mx-auto max-w-7xl pt-6">
      <PageHeader title="Holding not found" subtitle={ticker ? `You hold no open position in ${ticker}.` : undefined} />
      <Link to="/holdings" className="text-accent hover:underline">← Back to holdings</Link>
    </div>
  );
}

export default function HoldingDetailPage() {
  const { ticker } = useParams<{ ticker: string }>();
  const [range, setRange] = useState<Range>("1Y");

  const holding = useQuery({
    queryKey: ["holding", ticker],
    queryFn: async () => (await getApiHoldingsByTicker({ path: { ticker: ticker! }, throwOnError: true })).data,
    enabled: Boolean(ticker),
  });
  const h = holding.data;

  const prices = useQuery({
    queryKey: ["prices", h?.id, range],
    queryFn: async () =>
      (await getApiInstrumentsByIdPrices({ path: { id: h!.id! }, query: { from: rangeStart(range) }, throwOnError: true })).data,
    enabled: Boolean(h?.id),
    placeholderData: (previous) => previous,
  });

  useEffect(() => {
    if (h?.ticker) document.title = `${h.ticker} — Meridian`;
  }, [h?.ticker]);

  if (holding.isLoading) {
    return <div className="mx-auto max-w-7xl pt-6 text-sm text-muted-foreground">Loading…</div>;
  }
  if (!ticker || holding.isError || !h) {
    return <NotFound ticker={ticker} />;
  }

  const currency = h.currency ?? "EUR";
  const money = (value: number | undefined | null) => (value == null ? "—" : formatCurrencyPrecise(value, currency));
  const subtitle = [h.assetClass, h.sector, h.region].filter(Boolean).map(enumLabel).join(" · ");
  const series = prices.data ?? [];

  return (
    <div className="mx-auto max-w-7xl">
      <Link to="/holdings" className="mb-4 inline-flex items-center gap-1 text-sm text-muted-foreground hover:text-foreground">
        <ArrowLeft className="h-3.5 w-3.5" /> Holdings
      </Link>
      <PageHeader
        title={`${h.ticker} — ${h.name}`}
        subtitle={subtitle || undefined}
        actions={<Badge variant="secondary">{h.shares} shares @ avg {money(h.avgCost)}</Badge>}
      />

      <div className="grid grid-cols-2 gap-4 md:grid-cols-4">
        <KpiCard label="Price" value={money(h.price)} hint={h.priceAvailable ? undefined : "no market price imported yet"} />
        <KpiCard label="Market Value" value={money(h.marketValue)} />
        <KpiCard
          label="Unrealized"
          value={money(h.unrealizedGain)}
          delta={h.unrealizedGainPct != null ? formatPercent(h.unrealizedGainPct) : undefined}
          trend={h.unrealizedGain == null ? "neutral" : h.unrealizedGain >= 0 ? "up" : "down"}
        />
        <KpiCard
          label="Realized"
          value={money(h.realizedGain)}
          hint="from sells, after fees"
          trend={h.realizedGain == null || h.realizedGain === 0 ? "neutral" : h.realizedGain > 0 ? "up" : "down"}
        />
      </div>

      <div className="mt-6 rounded-lg border bg-card p-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h2 className="font-display text-base font-semibold">Price History</h2>
          <div className="flex rounded-md border bg-background p-0.5">
            {RANGES.map((r) => (
              <button
                key={r}
                onClick={() => setRange(r)}
                className={`rounded px-2.5 py-1 text-xs font-medium ${range === r ? "bg-primary text-primary-foreground" : "text-muted-foreground hover:text-foreground"}`}
              >
                {r}
              </button>
            ))}
          </div>
        </div>
        <div className="mt-4 h-72">
          {series.length === 0 ? (
            <div className="flex h-full items-center justify-center text-sm text-muted-foreground">
              {prices.isLoading ? "Loading prices…" : "No prices in this range. Import prices on the Market Data page."}
            </div>
          ) : (
            <ResponsiveContainer width="100%" height="100%">
              <LineChart data={series}>
                <CartesianGrid strokeDasharray="3 3" stroke="oklch(0.9 0.015 245)" vertical={false} />
                <XAxis dataKey="priceDate" tick={{ fontSize: 11 }} stroke="oklch(0.5 0.03 255)" minTickGap={30} />
                <YAxis tick={{ fontSize: 11 }} stroke="oklch(0.5 0.03 255)" domain={["auto", "auto"]} tickFormatter={(v) => Number(v).toFixed(0)} />
                <Tooltip
                  contentStyle={{ borderRadius: 8, border: "1px solid oklch(0.9 0.015 245)", fontSize: 12 }}
                  formatter={(v) => [money(Number(v)), "Close"]}
                />
                <Line type="monotone" dataKey="close" stroke="oklch(0.28 0.08 260)" strokeWidth={2} dot={false} />
              </LineChart>
            </ResponsiveContainer>
          )}
        </div>
      </div>

      <div className="mt-6 grid gap-4 lg:grid-cols-2">
        <div className="rounded-lg border bg-card p-5">
          <h2 className="font-display text-base font-semibold">Position</h2>
          <dl className="mt-4 grid grid-cols-2 gap-x-6 gap-y-3 text-sm">
            <Stat label="Shares" value={String(h.shares ?? "—")} />
            <Stat label="Average cost" value={money(h.avgCost)} />
            <Stat label="Cost basis (incl. fees)" value={money(h.costBasis)} />
            <Stat label="Market value" value={money(h.marketValue)} />
            <Stat label="Unrealized gain" value={money(h.unrealizedGain)} />
            <Stat label="Realized gain" value={money(h.realizedGain)} />
          </dl>
        </div>
        <Fundamentals holding={h} />
      </div>
    </div>
  );
}

/** Only rendered once fundamentals data exists for the instrument. */
function Fundamentals({ holding: h }: { holding: HoldingDetailDto }) {
  const stats: [string, string | null][] = [
    ["P/E", h.pe != null ? h.pe.toFixed(1) : null],
    ["Forward P/E", h.forwardPe != null ? h.forwardPe.toFixed(1) : null],
    ["EPS", h.eps != null ? h.eps.toFixed(2) : null],
    ["Revenue growth", h.revenueGrowthPct != null ? `${h.revenueGrowthPct.toFixed(1)}%` : null],
    ["ROE", h.roePct != null ? `${h.roePct.toFixed(1)}%` : null],
    ["Debt / Equity", h.debtEquity != null ? h.debtEquity.toFixed(2) : null],
    ["Dividend yield", h.dividendYieldPct != null ? `${h.dividendYieldPct.toFixed(2)}%` : null],
    ["Market cap", h.marketCapBillions != null ? `${h.marketCapBillions.toFixed(0)}B` : null],
  ];
  const available = stats.filter((stat): stat is [string, string] => stat[1] != null);
  if (available.length === 0) return null;
  return (
    <div className="rounded-lg border bg-card p-5">
      <h2 className="font-display text-base font-semibold">Key Stats</h2>
      <dl className="mt-4 grid grid-cols-2 gap-x-6 gap-y-3 text-sm">
        {available.map(([label, value]) => (
          <Stat key={label} label={label} value={value} />
        ))}
      </dl>
    </div>
  );
}

function Stat({ label, value }: { label: string; value: string }) {
  return (
    <>
      <dt className="text-muted-foreground">{label}</dt>
      <dd className="text-right font-medium tabular-nums">{value}</dd>
    </>
  );
}
