import { useEffect, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Activity, AlertTriangle, BarChart3, Gauge, ShieldAlert, TrendingDown } from "lucide-react";
import { ResponsiveContainer, RadialBarChart, RadialBar, PolarAngleAxis } from "recharts";
import { PageHeader } from "../components/PageHeader";
import { KpiCard } from "../components/KpiCard";
import { DataWarnings } from "../components/DataWarnings";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "../components/ui/select";
import { getApiRisk } from "../api/generated";
import type { ReferenceIndex } from "../api/generated/types.gen";
import { formatCurrency } from "../lib/format";

const BENCHMARKS: { label: string; value: ReferenceIndex }[] = [
  { label: "S&P 500", value: "SP_500" },
  { label: "MSCI World", value: "MSCI_WORLD" },
  { label: "NASDAQ 100", value: "NASDAQ_100" },
];

const pct = (value: number | undefined | null, digits = 2) => (value == null ? "—" : `${value.toFixed(digits)}%`);
const num = (value: number | undefined | null) => (value == null ? "—" : value.toFixed(2));

export default function RiskPage() {
  const [benchmark, setBenchmark] = useState<ReferenceIndex>("SP_500");

  useEffect(() => {
    document.title = "Risk Analytics — Meridian";
  }, []);

  const risk = useQuery({
    queryKey: ["risk", benchmark],
    queryFn: async () => (await getApiRisk({ query: { benchmark }, throwOnError: true })).data,
    placeholderData: (previous) => previous,
  });
  const r = risk.data;
  const volatility = r?.portfolioVolatilityPct;
  const varAmount = r?.valueAtRisk95Amount != null ? formatCurrency(r.valueAtRisk95Amount, r.currency) : "—";

  return (
    <div className="mx-auto max-w-7xl">
      <PageHeader
        title="Risk Analytics"
        subtitle={r ? `Based on ${r.observations} daily returns of the last year` : "Understand your portfolio's risk profile"}
        actions={
          <Select value={benchmark} onValueChange={(value) => setBenchmark(value as ReferenceIndex)}>
            <SelectTrigger className="w-44"><SelectValue /></SelectTrigger>
            <SelectContent>
              {BENCHMARKS.map((b) => (
                <SelectItem key={b.value} value={b.value}>Beta vs {b.label}</SelectItem>
              ))}
            </SelectContent>
          </Select>
        }
      />
      <DataWarnings warnings={r?.warnings} />
      {risk.isError && <p className="mb-4 text-sm text-destructive">Risk metrics could not be loaded.</p>}

      <div className="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-3">
        <KpiCard label="Portfolio Volatility" value={pct(volatility)} hint="annualized" icon={Activity} />
        <KpiCard
          label="Sharpe Ratio"
          value={num(r?.sharpeRatio)}
          hint={r ? `risk-free rate ${r.riskFreeRatePct.toFixed(1)}%` : "risk-adjusted return"}
          icon={Gauge}
          trend={r?.sharpeRatio != null && r.sharpeRatio >= 1 ? "up" : "neutral"}
        />
        <KpiCard label="Max Drawdown" value={pct(r?.maxDrawdownPct)} hint="largest historical loss" icon={TrendingDown} trend="down" />
        <KpiCard label="Beta" value={num(r?.beta)} hint={r ? `vs ${r.benchmarkName}` : "vs benchmark"} icon={BarChart3} />
        <KpiCard label="VaR (95%, 1 day)" value={pct(r?.valueAtRisk95Pct)} hint={`≈ ${varAmount}`} icon={ShieldAlert} trend="down" />
        <KpiCard label="Risk Score" value={r?.riskScoreLabel ?? "—"} hint="by annualized volatility" icon={AlertTriangle} />
      </div>

      <div className="mt-6 grid gap-4 lg:grid-cols-2">
        <div className="rounded-lg border bg-card p-5">
          <h2 className="font-display text-base font-semibold">Risk Gauge</h2>
          <p className="text-xs text-muted-foreground">Annualized volatility (scale 0–25 %)</p>
          <div className="mt-4 h-64">
            <ResponsiveContainer width="100%" height="100%">
              <RadialBarChart
                innerRadius="60%"
                outerRadius="100%"
                data={[{ name: "risk", value: Math.min(100, (volatility ?? 0) * 4), fill: "oklch(0.58 0.12 245)" }]}
                startAngle={180}
                endAngle={0}
              >
                <PolarAngleAxis type="number" domain={[0, 100]} tick={false} />
                <RadialBar background dataKey="value" cornerRadius={10} />
              </RadialBarChart>
            </ResponsiveContainer>
          </div>
          <div className="-mt-12 text-center">
            <p className="font-display text-3xl font-semibold tabular-nums">
              {volatility != null ? volatility.toFixed(1) : "—"}
              <span className="text-xl">%</span>
            </p>
            <p className="text-xs text-muted-foreground">annualized volatility</p>
          </div>
        </div>

        <div className="rounded-lg border bg-card p-5">
          <h2 className="font-display text-base font-semibold">Interpretation</h2>
          <p className="text-xs text-muted-foreground">What these numbers mean</p>
          {r && !r.sufficientData ? (
            <p className="mt-4 text-sm text-muted-foreground">
              Risk figures need at least a month of daily portfolio history. They appear automatically as your history grows.
            </p>
          ) : (
            <ul className="mt-4 space-y-3 text-sm">
              <Bullet title="Sharpe Ratio" value={num(r?.sharpeRatio)}>
                {r?.sharpeRatio != null && r.sharpeRatio >= 1
                  ? "Healthy risk-adjusted returns."
                  : "Returns are not strongly compensating for the risk taken."}
              </Bullet>
              <Bullet title="Beta" value={num(r?.beta)}>
                {r?.beta != null
                  ? `The portfolio moves ${r.beta < 1 ? "less" : "more"} than the ${r.benchmarkName} — a ${r.beta.toFixed(2)}× sensitivity.`
                  : "Import benchmark prices on the Market Data page to compute a beta."}
              </Bullet>
              <Bullet title="Max Drawdown" value={pct(r?.maxDrawdownPct)}>
                The worst peak-to-trough decline you've absorbed. Plan capital for at least this magnitude.
              </Bullet>
              <Bullet title="Value-at-Risk (95%)" value={varAmount}>
                On a bad day (worst 5% of the last year), you might expect a loss of around this size.
              </Bullet>
            </ul>
          )}
        </div>
      </div>
    </div>
  );
}

function Bullet({ title, value, children }: { title: string; value: string; children: React.ReactNode }) {
  return (
    <li className="flex gap-3">
      <div className="mt-0.5 h-2 w-2 shrink-0 rounded-full bg-accent" />
      <div>
        <p className="font-medium">
          {title} <span className="ml-1 font-mono text-xs text-accent">{value}</span>
        </p>
        <p className="text-muted-foreground">{children}</p>
      </div>
    </li>
  );
}
