import { useEffect, useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowDownLeft, ArrowUpRight, Coins, Percent, Receipt, Trash2, Wallet } from "lucide-react";
import { PageHeader } from "../components/PageHeader";
import { KpiCard } from "../components/KpiCard";
import { TransactionDialog } from "../components/TransactionDialog";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "../components/ui/select";
import { cn } from "../lib/utils";
import { formatCurrencyPrecise } from "../lib/portfolio-data";
import { deleteApiTransactionsById, getApiAccounts, getApiTransactions, getApiTransactionsMetrics } from "../api/generated";
import type { TransactionType } from "../api/generated/types.gen";
import { apiErrorMessage } from "../lib/api-errors";
import { isoCurrency } from "../lib/currency";
import { ACCOUNTS_QUERY_KEY } from "../lib/query-client";

const TYPE_CONFIG: Record<TransactionType, { badgeStyle: string; isInflow: boolean }> = {
  BUY: { badgeStyle: "bg-accent/15 text-accent", isInflow: false },
  SELL: { badgeStyle: "bg-warning/20 text-warning-foreground", isInflow: true },
  DIVIDEND: { badgeStyle: "bg-success/15 text-success", isInflow: true },
  DEPOSIT: { badgeStyle: "bg-primary/10 text-primary", isInflow: true },
  WITHDRAWAL: { badgeStyle: "bg-destructive/15 text-destructive", isInflow: false },
};

const TRANSACTION_TYPES = Object.keys(TYPE_CONFIG) as TransactionType[];
const ALL = "all";
const METRICS_PERIOD = "ytd";

export default function TransactionsPage() {
  const queryClient = useQueryClient();
  const [typeFilter, setTypeFilter] = useState<typeof ALL | TransactionType>(ALL);
  const [accountFilter, setAccountFilter] = useState<string>(ALL);
  const [deletingId, setDeletingId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    document.title = "Transactions — Meridian";
  }, []);

  const transactions = useQuery({
    queryKey: ["transactions", typeFilter, accountFilter],
    queryFn: async () =>
      (
        await getApiTransactions({
          query: {
            type: typeFilter === ALL ? undefined : typeFilter,
            accountId: accountFilter === ALL ? undefined : accountFilter,
          },
          throwOnError: true,
        })
      ).data,
  });
  const metrics = useQuery({
    queryKey: ["transactionMetrics", METRICS_PERIOD],
    queryFn: async () => (await getApiTransactionsMetrics({ query: { period: METRICS_PERIOD }, throwOnError: true })).data,
  });
  const accounts = useQuery({
    queryKey: ACCOUNTS_QUERY_KEY,
    queryFn: async () => (await getApiAccounts({ throwOnError: true })).data,
  });

  const refresh = () => {
    void queryClient.invalidateQueries({ queryKey: ["transactions"] });
    void queryClient.invalidateQueries({ queryKey: ["transactionMetrics"] });
  };

  const handleDelete = async (id?: string) => {
    if (!id || !window.confirm("Are you sure you want to delete this transaction?")) return;
    setDeletingId(id);
    setError(null);
    const { error: apiError } = await deleteApiTransactionsById({ path: { id } });
    setDeletingId(null);
    if (apiError) setError(apiErrorMessage(apiError, "The transaction could not be deleted."));
    refresh();
  };

  const txs = transactions.data ?? [];
  const m = metrics.data;
  const baseCurrency = isoCurrency(m?.currency);
  const formatBase = (value: number) => formatCurrencyPrecise(value, baseCurrency);

  return (
    <div className="mx-auto max-w-7xl px-4 py-6">
      <PageHeader
        title="Transactions"
        subtitle="All activity, settlement details, and history"
        actions={<TransactionDialog onCreate={refresh} />}
      />

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <KpiCard label="Total Dividends (YTD)" value={m ? formatBase(m.totalDividends) : "—"} trend="up" icon={Coins} />
        <KpiCard
          label="Net Capital Inflow (YTD)"
          value={m ? formatBase(m.netCapitalInflow) : "—"}
          trend={m && m.netCapitalInflow >= 0 ? "up" : "down"}
          icon={Wallet}
        />
        <KpiCard label="Trading Volume (YTD)" value={m ? formatBase(m.totalVolume) : "—"} trend="up" icon={Receipt} />
        <KpiCard label="Fees & Taxes (YTD)" value={m ? formatBase(m.totalFees + m.totalTaxes) : "—"} trend="down" icon={Percent} />
      </div>
      {m && !m.complete && (
        <p className="mt-2 text-xs text-warning-foreground">
          Some transactions are missing from these totals because no FX rate into {baseCurrency} is stored yet (see Market Data).
        </p>
      )}

      <div className="mt-6 mb-4 flex flex-wrap items-center gap-3">
        <Select value={typeFilter} onValueChange={(v) => setTypeFilter(v as typeof typeFilter)}>
          <SelectTrigger className="w-48"><SelectValue placeholder="Select type" /></SelectTrigger>
          <SelectContent>
            <SelectItem value={ALL}>All types</SelectItem>
            {TRANSACTION_TYPES.map((type) => (
              <SelectItem key={type} value={type}>
                {type.charAt(0) + type.slice(1).toLowerCase()}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
        <Select value={accountFilter} onValueChange={setAccountFilter}>
          <SelectTrigger className="w-56"><SelectValue placeholder="Select account" /></SelectTrigger>
          <SelectContent>
            <SelectItem value={ALL}>All accounts</SelectItem>
            {(accounts.data ?? []).map((account) => (
              <SelectItem key={account.id} value={account.id!}>
                {account.name}{account.archived ? " (archived)" : ""}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
        <span className="text-sm text-muted-foreground">{txs.length} entries</span>
      </div>
      {error && <p className="mb-3 text-sm text-destructive">{error}</p>}

      <div className="overflow-hidden rounded-lg border bg-card shadow-sm">
        <table className="w-full text-sm">
          <thead className="border-b bg-muted/40 text-xs uppercase tracking-wider text-muted-foreground">
            <tr>
              <th className="px-4 py-3 text-left font-medium">Date</th>
              <th className="px-4 py-3 text-left font-medium">Type</th>
              <th className="px-4 py-3 text-left font-medium">Asset</th>
              <th className="px-4 py-3 text-left font-medium">Account</th>
              <th className="px-4 py-3 text-right font-medium">Quantity</th>
              <th className="px-4 py-3 text-right font-medium">Unit Price</th>
              <th className="px-4 py-3 text-right font-medium">Fees / Tax</th>
              <th className="px-4 py-3 text-right font-medium">Gross Amount</th>
              <th className="px-4 py-3 text-center font-medium w-12">Actions</th>
            </tr>
          </thead>
          <tbody>
            {transactions.isLoading ? (
              <tr>
                <td colSpan={9} className="px-4 py-8 text-center text-muted-foreground">Loading transactions...</td>
              </tr>
            ) : transactions.isError ? (
              <tr>
                <td colSpan={9} className="px-4 py-8 text-center text-destructive">Transactions could not be loaded.</td>
              </tr>
            ) : txs.length === 0 ? (
              <tr>
                <td colSpan={9} className="px-4 py-8 text-center text-muted-foreground">No transactions found.</td>
              </tr>
            ) : (
              txs.map((t, idx) => {
                const config = TYPE_CONFIG[t.type];
                const currency = isoCurrency(t.currency);
                const format = (value: number) => formatCurrencyPrecise(value, currency);
                const costs = (t.fee ?? 0) + (t.tax ?? 0);
                const formattedDate = t.timestamp ? String(t.timestamp).split("T")[0] : "—";

                return (
                  <tr key={t.id ?? idx} className="border-b transition-colors last:border-0 hover:bg-muted/30" title={t.comment ?? undefined}>
                    <td className="px-4 py-3 tabular-nums text-muted-foreground">{formattedDate}</td>
                    <td className="px-4 py-3">
                      <span className={cn("inline-flex items-center gap-1 rounded-md px-2 py-0.5 text-xs font-medium", config.badgeStyle)}>
                        {config.isInflow ? <ArrowDownLeft className="h-3 w-3" /> : <ArrowUpRight className="h-3 w-3" />}
                        {t.type}
                      </span>
                    </td>
                    <td className="px-4 py-3">
                      {t.ticker ? <span className="font-mono font-semibold">{t.ticker}</span> : <span className="text-muted-foreground">—</span>}
                    </td>
                    <td className="px-4 py-3 text-muted-foreground">{t.accountName ?? "—"}</td>
                    <td className="px-4 py-3 text-right tabular-nums">{t.quantity ?? "—"}</td>
                    <td className="px-4 py-3 text-right tabular-nums">{t.unitPrice !== undefined ? format(t.unitPrice) : "—"}</td>
                    <td className="px-4 py-3 text-right tabular-nums text-muted-foreground">{costs > 0 ? format(costs) : "—"}</td>
                    <td className={cn("px-4 py-3 text-right font-medium tabular-nums", config.isInflow ? "text-success" : "text-foreground")}>
                      {config.isInflow ? "+" : "-"}{format(t.grossAmount ?? 0)}
                    </td>
                    <td className="px-4 py-3 text-center">
                      <button
                        onClick={() => void handleDelete(t.id)}
                        disabled={deletingId === t.id}
                        className="rounded p-1 text-muted-foreground hover:bg-destructive/10 hover:text-destructive transition-colors disabled:opacity-50"
                        title="Delete transaction"
                      >
                        <Trash2 className="h-4 w-4" />
                      </button>
                    </td>
                  </tr>
                );
              })
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
}
