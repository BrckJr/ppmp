import { Link } from "react-router";
import { useMemo, useState, useEffect } from "react";
import { useQuery } from "@tanstack/react-query";
import { ArrowUpDown, Search } from "lucide-react";
import { PageHeader } from "../components/PageHeader";
import { Input } from "../components/ui/input";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "../components/ui/select";
import { Badge } from "../components/ui/badge";
import { cn } from "../lib/utils";
import { getApiHoldings } from "../api/generated";
import type { AssetClass } from "../api/generated/types.gen";
import { enumLabel, formatCurrencyPrecise, formatPercent } from "../lib/format";

type SortKey = "ticker" | "value" | "gain" | "gainPct";
const ASSET_CLASSES: AssetClass[] = ["STOCKS", "ETFS", "BONDS", "CRYPTO"];

export default function HoldingsPage() {
  const [query, setQuery] = useState("");
  const [assetFilter, setAssetFilter] = useState<string>("all");
  const [sortKey, setSortKey] = useState<SortKey>("value");
  const [dir, setDir] = useState<"asc" | "desc">("desc");

  useEffect(() => {
    document.title = "Holdings — Meridian";
  }, []);

  const holdingsQuery = useQuery({
    queryKey: ["holdings"],
    queryFn: async () => (await getApiHoldings({ throwOnError: true })).data,
  });
  const holdings = useMemo(() => holdingsQuery.data?.holdings ?? [], [holdingsQuery.data]);

  const rows = useMemo(() => {
    const filtered = holdings.filter((h) => {
      if (assetFilter !== "all" && h.assetClass !== assetFilter) return false;
      if (!query) return true;
      const q = query.toLowerCase();
      return (h.ticker ?? "").toLowerCase().includes(q) || (h.name ?? "").toLowerCase().includes(q);
    });
    // Positions without a market price sort last; values are in each position's own currency
    const metric = (h: (typeof holdings)[number]) => {
      switch (sortKey) {
        case "value": return h.marketValue;
        case "gain": return h.unrealizedGain;
        case "gainPct": return h.unrealizedGainPct;
        default: return undefined;
      }
    };
    return [...filtered].sort((a, b) => {
      const mult = dir === "asc" ? 1 : -1;
      if (sortKey === "ticker") return (a.ticker ?? "").localeCompare(b.ticker ?? "") * mult;
      const left = metric(a);
      const right = metric(b);
      if (left == null || right == null) return left == null ? (right == null ? 0 : 1) : -1;
      return (left - right) * mult;
    });
  }, [holdings, query, assetFilter, sortKey, dir]);

  function toggleSort(k: SortKey) {
    if (sortKey === k) setDir(dir === "asc" ? "desc" : "asc");
    else { setSortKey(k); setDir("desc"); }
  }

  return (
    <div className="mx-auto max-w-7xl">
      <PageHeader title="Holdings" subtitle={`${holdings.length} open positions · values in each position’s currency`} />

      <div className="mb-4 flex flex-wrap items-center gap-3">
        <div className="relative flex-1 min-w-64">
          <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground" />
          <Input placeholder="Search ticker or company..." value={query} onChange={(e) => setQuery(e.target.value)} className="pl-9" />
        </div>
        <Select value={assetFilter} onValueChange={setAssetFilter}>
          <SelectTrigger className="w-40"><SelectValue /></SelectTrigger>
          <SelectContent>
            <SelectItem value="all">All asset classes</SelectItem>
            {ASSET_CLASSES.map((assetClass) => (
              <SelectItem key={assetClass} value={assetClass}>{enumLabel(assetClass)}</SelectItem>
            ))}
          </SelectContent>
        </Select>
      </div>

      <div className="overflow-hidden rounded-lg border bg-card">
        <table className="w-full text-sm">
          <thead className="border-b bg-muted/40 text-xs uppercase tracking-wider text-muted-foreground">
            <tr>
              <Th onClick={() => toggleSort("ticker")} active={sortKey === "ticker"}>Ticker</Th>
              <th className="px-4 py-3 text-left font-medium">Name</th>
              <th className="px-4 py-3 text-right font-medium">Shares</th>
              <th className="px-4 py-3 text-right font-medium">Price</th>
              <Th onClick={() => toggleSort("value")} active={sortKey === "value"} align="right">Value</Th>
              <Th onClick={() => toggleSort("gain")} active={sortKey === "gain"} align="right">Gain</Th>
              <Th onClick={() => toggleSort("gainPct")} active={sortKey === "gainPct"} align="right">%</Th>
            </tr>
          </thead>
          <tbody>
            {rows.map((h) => {
              const currency = h.currency ?? "EUR";
              const gain = h.unrealizedGain;
              const pct = h.unrealizedGainPct;
              return (
                <tr key={h.id ?? h.ticker} className="border-b transition-colors last:border-0 hover:bg-muted/30">
                  <td className="px-4 py-3">
                    <Link to={`/holdings/${encodeURIComponent(h.ticker ?? "")}`} className="font-mono font-semibold text-foreground hover:text-accent">
                      {h.ticker}
                    </Link>
                  </td>
                  <td className="px-4 py-3">
                    <div className="font-medium">{h.name}</div>
                    {h.assetClass && <Badge variant="secondary" className="mt-0.5 text-[10px]">{enumLabel(h.assetClass)}</Badge>}
                  </td>
                  <td className="px-4 py-3 text-right tabular-nums">{h.shares}</td>
                  <td className="px-4 py-3 text-right tabular-nums">
                    {h.price != null ? formatCurrencyPrecise(h.price, currency) : <span className="text-muted-foreground" title="No market price imported yet">—</span>}
                  </td>
                  <td className="px-4 py-3 text-right font-medium tabular-nums">{h.marketValue != null ? formatCurrencyPrecise(h.marketValue, currency) : "—"}</td>
                  <td className={cn("px-4 py-3 text-right tabular-nums", gain == null ? "text-muted-foreground" : gain >= 0 ? "text-success" : "text-destructive")}>
                    {gain == null ? "—" : `${gain >= 0 ? "+" : ""}${formatCurrencyPrecise(gain, currency)}`}
                  </td>
                  <td className={cn("px-4 py-3 text-right font-medium tabular-nums", pct == null ? "text-muted-foreground" : pct >= 0 ? "text-success" : "text-destructive")}>
                    {pct == null ? "—" : formatPercent(pct)}
                  </td>
                </tr>
              );
            })}
            {rows.length === 0 && (
              <tr>
                <td colSpan={7} className="px-4 py-8 text-center text-muted-foreground">
                  {holdingsQuery.isLoading ? "Loading holdings…" : holdingsQuery.isError ? "Holdings could not be loaded." : holdings.length === 0 ? "No open positions yet." : "No matches"}
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
}

function Th({ children, onClick, active, align = "left" }: { children: React.ReactNode; onClick: () => void; active: boolean; align?: "left" | "right" }) {
  return (
    <th className={cn("px-4 py-3 font-medium", align === "right" ? "text-right" : "text-left")}>
      <button onClick={onClick} className={cn("inline-flex items-center gap-1 hover:text-foreground", active && "text-foreground")}>
        {children}
        <ArrowUpDown className="h-3 w-3" />
      </button>
    </th>
  );
}