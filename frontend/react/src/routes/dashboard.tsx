import { useEffect } from "react";
import { useQuery } from "@tanstack/react-query";
import { Wallet, TrendingUp, Activity, PiggyBank, Coins, Percent } from "lucide-react";
import { PieChart, Pie, Cell, ResponsiveContainer, BarChart, Bar, XAxis, YAxis, Tooltip, CartesianGrid, AreaChart, Area, Legend } from "recharts";
import { KpiCard } from "../components/KpiCard";
import { PageHeader } from "../components/PageHeader";
import { DataWarnings } from "../components/DataWarnings";
import { getApiDashboard } from "../api/generated";
import { enumLabel, formatCurrency, formatCurrencyCompact, formatPercent } from "../lib/format";

const CHART_COLORS = ["oklch(0.28 0.08 260)", "oklch(0.45 0.12 250)", "oklch(0.58 0.12 245)", "oklch(0.72 0.1 235)", "oklch(0.85 0.06 230)"];

export default function DashboardPage() {
  useEffect(() => {
    document.title = "Dashboard — Meridian";
  }, []);

  const dashboard = useQuery({
    queryKey: ["dashboard"],
    queryFn: async () => (await getApiDashboard({ throwOnError: true })).data,
  });
  const data = dashboard.data;

  if (dashboard.isLoading) {
    return (
      <div className="mx-auto max-w-7xl">
        <PageHeader title="How are you doing today?" subtitle="Loading…" />
      </div>
    );
  }

  if (dashboard.isError) {
    return (
      <div className="mx-auto max-w-7xl">
        <PageHeader title="How are you doing today?" subtitle="" />
        <div className="mt-6 rounded-lg border bg-card p-5 text-sm text-destructive">The dashboard could not be loaded.</div>
      </div>
    );
  }

  // Fall back to safe defaults if needed
  const kpis = data?.kpis ?? {};
  const equityCurve = data?.portfolioValueCurve ?? [];
  const currency = data?.currency ?? "EUR";
  const money = (value: number) => formatCurrency(value, currency);
  const withLabels = (slices: { name?: string; percentage?: number }[]) => slices.map((slice) => ({ ...slice, name: enumLabel(slice.name) }));
  const allocationByAssetClass = withLabels(data?.allocationByAssetClass ?? []);
  const allocationBySector = withLabels(data?.allocationBySector ?? []);
  const allocationByRegion = withLabels(data?.allocationByRegion ?? []);

  const totalValue = kpis.totalPortfolioValue ?? 0;
  const totalReturnPct = kpis.totalPortfolioReturnPct ?? 0;
  const dailyPL = kpis.dailyTotalPortfolioPL ?? 0;
  const dailyPLPct = kpis.dailyTotalPortfolioPLPct ?? 0;
  const totalGain = kpis.totalPortfolioGain ?? 0;
  const annualizedReturn = kpis.totalPortfolioAnnualizedReturn ?? 0;
  const cashPosition = kpis.totalPortfolioCashPosition ?? 0;
  const totalInvested = kpis.totalPortfolioInitialInvested ?? 0;

  const cashPct = totalValue > 0 ? (cashPosition / totalValue) * 100 : 0;
  const regionTotal = allocationByRegion.reduce((sum, x) => sum + (x.percentage ?? 0), 0);

  return (
    <div className="mx-auto max-w-7xl">
      <PageHeader
        title="How are you doing today?"
        subtitle={new Date().toLocaleDateString("en-US", { weekday: "long", month: "long", day: "numeric", year: "numeric" })}
      />
      <DataWarnings warnings={data?.warnings} />

      <div className="grid grid-cols-2 gap-4 md:grid-cols-3 lg:grid-cols-6">
        <KpiCard label="Portfolio Value" value={money(totalValue)} delta={formatPercent(totalReturnPct)} trend={totalReturnPct >= 0 ? "up" : "down"} icon={Wallet} />
        <KpiCard label="Daily P/L" value={money(dailyPL)} delta={formatPercent(dailyPLPct)} trend={dailyPL >= 0 ? "up" : "down"} icon={Activity} />
        <KpiCard label="Total Return" value={money(totalGain)} delta={formatPercent(totalReturnPct)} trend={totalGain >= 0 ? "up" : "down"} icon={TrendingUp} />
        <KpiCard label="Annualized" value={`${annualizedReturn.toFixed(1)}%`} hint={`time-weighted, in ${currency}`} icon={Percent} />
        <KpiCard label="Cash" value={money(cashPosition)} hint={`${cashPct.toFixed(1)}% of total`} icon={PiggyBank} />
        <KpiCard label="Invested" value={money(totalInvested)} hint="net deposits" icon={Coins} />
      </div>

      <div className="mt-6 grid gap-4 lg:grid-cols-3">
        <div className="rounded-lg border bg-card p-5 lg:col-span-2">
          <h2 className="font-display text-base font-semibold">Portfolio Value</h2>
          <p className="text-xs text-muted-foreground">Last 24 months</p>
          <div className="mt-4 h-72">
            {equityCurve.length === 0 ? (
              <div className="flex h-full items-center justify-center text-sm text-muted-foreground">
                No portfolio history yet
              </div>
            ) : (
              <ResponsiveContainer width="100%" height="100%">
                <AreaChart data={equityCurve}>
                  <defs>
                    <linearGradient id="g1" x1="0" y1="0" x2="0" y2="1">
                      <stop offset="0%" stopColor="oklch(0.58 0.12 245)" stopOpacity={0.4} />
                      <stop offset="100%" stopColor="oklch(0.58 0.12 245)" stopOpacity={0} />
                    </linearGradient>
                  </defs>
                  <CartesianGrid strokeDasharray="3 3" stroke="oklch(0.9 0.015 245)" vertical={false} />
                  <XAxis dataKey="date" tick={{ fontSize: 11 }} stroke="oklch(0.5 0.03 255)" minTickGap={40} />
                  <YAxis tick={{ fontSize: 11 }} stroke="oklch(0.5 0.03 255)" domain={["auto", "auto"]} tickFormatter={(v) => formatCurrencyCompact(Number(v), currency)} />
                  <Tooltip contentStyle={{ borderRadius: 8, border: "1px solid oklch(0.9 0.015 245)", fontSize: 12 }} formatter={(v) => money(Number(v))} />
                  <Area type="monotone" dataKey="value" stroke="oklch(0.28 0.08 260)" strokeWidth={2} fill="url(#g1)" />
                </AreaChart>
              </ResponsiveContainer>
            )}
          </div>
        </div>

        <div className="rounded-lg border bg-card p-5">
          <h2 className="font-display text-base font-semibold">Asset Allocation</h2>
          <p className="text-xs text-muted-foreground">Breakdown by class</p>
          <div className="mt-4 h-72">
            {allocationByAssetClass.length === 0 ? (
              <div className="flex h-full items-center justify-center text-sm text-muted-foreground">
                No allocation data yet
              </div>
            ) : (
              <ResponsiveContainer width="100%" height="100%">
                <PieChart>
                  <Pie data={allocationByAssetClass} dataKey="percentage" nameKey="name" innerRadius={50} outerRadius={90} paddingAngle={2}>
                    {allocationByAssetClass.map((_, i) => <Cell key={i} fill={CHART_COLORS[i % CHART_COLORS.length]} />)}
                  </Pie>
                  <Tooltip contentStyle={{ borderRadius: 8, border: "1px solid oklch(0.9 0.015 245)", fontSize: 12 }} formatter={(v) => `${Number(v).toFixed(1)}%`} />
                  <Legend wrapperStyle={{ fontSize: 11 }} />
                </PieChart>
              </ResponsiveContainer>
            )}
          </div>
        </div>
      </div>

      <div className="mt-6 grid gap-4 lg:grid-cols-2">
        <div className="rounded-lg border bg-card p-5">
          <h2 className="font-display text-base font-semibold">Sector Allocation</h2>
          <p className="text-xs text-muted-foreground">Across all equity holdings</p>
          <div className="mt-4 h-64">
            {allocationBySector.length === 0 ? (
              <div className="flex h-full items-center justify-center text-sm text-muted-foreground">
                No sector data yet
              </div>
            ) : (
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={allocationBySector} layout="vertical" margin={{ left: 20 }}>
                  <CartesianGrid strokeDasharray="3 3" stroke="oklch(0.9 0.015 245)" horizontal={false} />
                  <XAxis type="number" tick={{ fontSize: 11 }} stroke="oklch(0.5 0.03 255)" tickFormatter={(v) => `${v}%`} />
                  <YAxis type="category" dataKey="name" tick={{ fontSize: 11 }} stroke="oklch(0.5 0.03 255)" width={90} />
                  <Tooltip contentStyle={{ borderRadius: 8, border: "1px solid oklch(0.9 0.015 245)", fontSize: 12 }} formatter={(v) => `${Number(v).toFixed(1)}%`} />
                  <Bar dataKey="percentage" fill="oklch(0.58 0.12 245)" radius={[0, 4, 4, 0]} />
                </BarChart>
              </ResponsiveContainer>
            )}
          </div>
        </div>

        <div className="rounded-lg border bg-card p-5">
          <h2 className="font-display text-base font-semibold">Geographic Allocation</h2>
          <p className="text-xs text-muted-foreground">Exposure by region</p>
          <div className="mt-4 space-y-3">
            {allocationByRegion.length === 0 ? (
              <div className="flex h-24 items-center justify-center text-sm text-muted-foreground">
                No region data yet
              </div>
            ) : (
              allocationByRegion.map((r) => {
                const pct = r.percentage ?? 0;
                const share = regionTotal > 0 ? (pct / regionTotal) * 100 : 0;
                return (
                  <div key={r.name}>
                    <div className="mb-1 flex items-center justify-between text-sm">
                      <span className="font-medium">{r.name}</span>
                      <span className="tabular-nums text-muted-foreground">
                        {pct.toFixed(1)}% <span className="ml-2 text-xs">{share.toFixed(1)}% of classified</span>
                      </span>
                    </div>
                    <div className="h-2 overflow-hidden rounded-full bg-muted">
                      <div className="h-full rounded-full bg-accent transition-all" style={{ width: `${pct}%` }} />
                    </div>
                  </div>
                );
              })
            )}
          </div>
        </div>
      </div>
    </div>
  );
}