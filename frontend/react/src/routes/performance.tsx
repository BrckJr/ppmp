import { useEffect, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { LineChart, Line, ResponsiveContainer, XAxis, YAxis, Tooltip, CartesianGrid, AreaChart, Area, Legend } from "recharts";
import { PageHeader } from "../components/PageHeader";
import { DataWarnings } from "../components/DataWarnings";
import { getApiPerformance } from "../api/generated";
import type { ReferenceIndex, TimeRange } from "../api/generated/types.gen";
import { formatCurrency, formatPercent } from "../lib/format";

const RANGES: { label: string; value: TimeRange }[] = [
  { label: "1M", value: "ONE_M" },
  { label: "3M", value: "THREE_M" },
  { label: "6M", value: "SIX_M" },
  { label: "YTD", value: "YTD" },
  { label: "1Y", value: "ONE_Y" },
  { label: "5Y", value: "FIVE_Y" },
  { label: "Max", value: "MAX" },
];
const BENCHMARKS: { label: string; value: ReferenceIndex }[] = [
  { label: "S&P 500", value: "SP_500" },
  { label: "MSCI World", value: "MSCI_WORLD" },
  { label: "NASDAQ 100", value: "NASDAQ_100" },
];
const TOOLTIP_STYLE = { borderRadius: 8, border: "1px solid oklch(0.9 0.015 245)", fontSize: 12 };
const percentTick = (v: number) => `${v.toFixed(0)}%`;
const percentValue = (v: unknown) => (typeof v === "number" ? `${v.toFixed(2)}%` : "—");

export default function PerformancePage() {
  const [range, setRange] = useState<TimeRange>("ONE_Y");
  const [benchmark, setBenchmark] = useState<ReferenceIndex>("SP_500");

  useEffect(() => {
    document.title = "Performance — Meridian";
  }, []);

  const performance = useQuery({
    queryKey: ["performance", range, benchmark],
    queryFn: async () => (await getApiPerformance({ query: { range, benchmark }, throwOnError: true })).data,
    placeholderData: (previous) => previous,
  });
  const data = performance.data;
  const benchmarkLabel = BENCHMARKS.find((b) => b.value === benchmark)?.label ?? benchmark;
  const curve = data?.equityCurve ?? [];
  const isEmpty = !performance.isLoading && curve.length === 0;

  return (
    <div className="mx-auto max-w-7xl">
      <PageHeader title="Performance" subtitle="Time-weighted return, benchmark comparison, and risk over time" />
      <DataWarnings warnings={data?.warnings} />
      {performance.isError && <p className="mb-4 text-sm text-destructive">Performance data could not be loaded.</p>}

      <div className="rounded-lg border bg-card p-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="font-display text-base font-semibold">Return vs {benchmarkLabel}</h2>
            <p className="text-xs text-muted-foreground">
              {data?.portfolioReturnPct != null ? (
                <>
                  Portfolio {formatPercent(data.portfolioReturnPct)}
                  {data.benchmarkReturnPct != null && <> · {benchmarkLabel} {formatPercent(data.benchmarkReturnPct)}</>}
                  {" "}in this range (time-weighted, deposits and withdrawals removed)
                </>
              ) : (
                "Cumulative time-weighted return"
              )}
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <ToggleGroup options={RANGES} value={range} onChange={setRange} activeClass="bg-primary text-primary-foreground" />
            <ToggleGroup options={BENCHMARKS} value={benchmark} onChange={setBenchmark} activeClass="bg-accent text-accent-foreground" />
          </div>
        </div>
        <div className="mt-4 h-80">
          {isEmpty ? (
            <EmptyChart text="No portfolio history yet. Record transactions to see your performance." />
          ) : (
            <ResponsiveContainer width="100%" height="100%">
              <AreaChart data={curve}>
                <defs>
                  <linearGradient id="pv" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="0%" stopColor="oklch(0.28 0.08 260)" stopOpacity={0.35} />
                    <stop offset="100%" stopColor="oklch(0.28 0.08 260)" stopOpacity={0} />
                  </linearGradient>
                </defs>
                <CartesianGrid strokeDasharray="3 3" stroke="oklch(0.9 0.015 245)" vertical={false} />
                <XAxis dataKey="date" tick={{ fontSize: 11 }} stroke="oklch(0.5 0.03 255)" minTickGap={40} />
                <YAxis tick={{ fontSize: 11 }} stroke="oklch(0.5 0.03 255)" tickFormatter={percentTick} />
                <Tooltip
                  contentStyle={TOOLTIP_STYLE}
                  formatter={(v, name, item) =>
                    name === "Portfolio" && data
                      ? [`${percentValue(v)} (${formatCurrency(Number(item.payload.value), data.currency)})`, name]
                      : [percentValue(v), name]
                  }
                />
                <Legend wrapperStyle={{ fontSize: 11 }} />
                <Area type="monotone" dataKey="portfolioReturnPct" name="Portfolio" stroke="oklch(0.28 0.08 260)" strokeWidth={2} fill="url(#pv)" />
                {data?.benchmarkAvailable && (
                  <Line type="monotone" dataKey="benchmarkReturnPct" name={benchmarkLabel} stroke="oklch(0.72 0.1 235)" strokeWidth={2} strokeDasharray="4 4" dot={false} />
                )}
              </AreaChart>
            </ResponsiveContainer>
          )}
        </div>
      </div>

      <div className="mt-6 grid gap-4 lg:grid-cols-2">
        <div className="rounded-lg border bg-card p-5">
          <h2 className="font-display text-base font-semibold">Drawdowns</h2>
          <p className="text-xs text-muted-foreground">Decline from the running peak within the range</p>
          <div className="mt-4 h-64">
            {isEmpty ? (
              <EmptyChart text="No data yet" />
            ) : (
              <ResponsiveContainer width="100%" height="100%">
                <AreaChart data={data?.drawdownSeries ?? []}>
                  <defs>
                    <linearGradient id="dd" x1="0" y1="0" x2="0" y2="1">
                      <stop offset="0%" stopColor="oklch(0.58 0.22 25)" stopOpacity={0.05} />
                      <stop offset="100%" stopColor="oklch(0.58 0.22 25)" stopOpacity={0.4} />
                    </linearGradient>
                  </defs>
                  <CartesianGrid strokeDasharray="3 3" stroke="oklch(0.9 0.015 245)" vertical={false} />
                  <XAxis dataKey="date" tick={{ fontSize: 11 }} stroke="oklch(0.5 0.03 255)" minTickGap={40} />
                  <YAxis tick={{ fontSize: 11 }} stroke="oklch(0.5 0.03 255)" tickFormatter={percentTick} />
                  <Tooltip contentStyle={TOOLTIP_STYLE} formatter={(v) => [percentValue(v), "Drawdown"]} />
                  <Area type="monotone" dataKey="dd" stroke="oklch(0.58 0.22 25)" strokeWidth={2} fill="url(#dd)" />
                </AreaChart>
              </ResponsiveContainer>
            )}
          </div>
        </div>

        <div className="rounded-lg border bg-card p-5">
          <h2 className="font-display text-base font-semibold">Rolling Volatility</h2>
          <p className="text-xs text-muted-foreground">6-month annualized, from daily returns</p>
          <div className="mt-4 h-64">
            {(data?.rollingVol ?? []).length === 0 ? (
              <EmptyChart text="Needs about one month of history" />
            ) : (
              <ResponsiveContainer width="100%" height="100%">
                <LineChart data={data?.rollingVol ?? []}>
                  <CartesianGrid strokeDasharray="3 3" stroke="oklch(0.9 0.015 245)" vertical={false} />
                  <XAxis dataKey="date" tick={{ fontSize: 11 }} stroke="oklch(0.5 0.03 255)" minTickGap={40} />
                  <YAxis tick={{ fontSize: 11 }} stroke="oklch(0.5 0.03 255)" tickFormatter={percentTick} />
                  <Tooltip contentStyle={TOOLTIP_STYLE} formatter={(v) => [percentValue(v), "Volatility"]} />
                  <Line type="monotone" dataKey="volatility" stroke="oklch(0.45 0.12 250)" strokeWidth={2} dot={false} />
                </LineChart>
              </ResponsiveContainer>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}

function ToggleGroup<T extends string>({
  options,
  value,
  onChange,
  activeClass,
}: {
  options: { label: string; value: T }[];
  value: T;
  onChange: (value: T) => void;
  activeClass: string;
}) {
  return (
    <div className="flex rounded-md border bg-background p-0.5">
      {options.map((option) => (
        <button
          key={option.value}
          onClick={() => onChange(option.value)}
          className={`rounded px-2.5 py-1 text-xs font-medium transition ${value === option.value ? activeClass : "text-muted-foreground hover:text-foreground"}`}
        >
          {option.label}
        </button>
      ))}
    </div>
  );
}

function EmptyChart({ text }: { text: string }) {
  return <div className="flex h-full items-center justify-center text-sm text-muted-foreground">{text}</div>;
}
