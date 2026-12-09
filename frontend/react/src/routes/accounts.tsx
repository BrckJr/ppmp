import { useEffect, useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Archive, ArchiveRestore, Landmark, Pencil, Plus, Trash2 } from "lucide-react";
import { PageHeader } from "../components/PageHeader";
import { AccountDialog, ACCOUNT_TYPE_LABELS } from "../components/AccountDialog";
import { Button } from "../components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "../components/ui/card";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "../components/ui/select";
import { deleteApiAccountsById, getApiAccounts, putApiAccountsById, putApiAuthMePreferences } from "../api/generated";
import type { AccountDto, Currency } from "../api/generated/types.gen";
import { apiErrorMessage } from "../lib/api-errors";
import { useAuth, type AuthUser } from "../lib/auth";
import { CURRENCIES, currencyLabel } from "../lib/currency";
import { ACCOUNTS_QUERY_KEY } from "../lib/query-client";
import { cn } from "../lib/utils";

export default function AccountsPage() {
  const { user, updateUser } = useAuth();
  const queryClient = useQueryClient();
  const [message, setMessage] = useState<{ kind: "error" | "info"; text: string } | null>(null);
  const [busyId, setBusyId] = useState<string | null>(null);
  const baseCurrency = (user?.baseCurrency ?? "EUR") as Currency;

  useEffect(() => {
    document.title = "Accounts — Meridian";
  }, []);

  const accounts = useQuery({
    queryKey: ACCOUNTS_QUERY_KEY,
    queryFn: async () => (await getApiAccounts({ throwOnError: true })).data,
  });

  const refresh = () => queryClient.invalidateQueries({ queryKey: ACCOUNTS_QUERY_KEY });

  async function changeBaseCurrency(currency: Currency) {
    setMessage(null);
    const { data, error } = await putApiAuthMePreferences({ body: { baseCurrency: currency } });
    if (error || !data) {
      setMessage({ kind: "error", text: apiErrorMessage(error, "The base currency could not be changed.") });
      return;
    }
    updateUser(data as AuthUser);
    setMessage({ kind: "info", text: `All totals are now reported in ${currencyLabel(currency)}.` });
  }

  async function toggleArchived(account: AccountDto) {
    if (!account.id) return;
    setBusyId(account.id);
    setMessage(null);
    const { error } = await putApiAccountsById({
      path: { id: account.id },
      body: { name: account.name, type: account.type, institution: account.institution, archived: !account.archived },
    });
    setBusyId(null);
    if (error) setMessage({ kind: "error", text: apiErrorMessage(error, "The account could not be updated.") });
    void refresh();
  }

  async function remove(account: AccountDto) {
    if (!account.id || !window.confirm(`Delete the account "${account.name}"?`)) return;
    setBusyId(account.id);
    setMessage(null);
    const { error } = await deleteApiAccountsById({ path: { id: account.id } });
    setBusyId(null);
    if (error) {
      setMessage({ kind: "error", text: apiErrorMessage(error, "The account could not be deleted.") });
      return;
    }
    void refresh();
  }

  const rows = accounts.data ?? [];

  return (
    <div className="mx-auto max-w-7xl px-4 py-6">
      <PageHeader
        title="Accounts"
        subtitle="Banks, brokers and wallets your transactions are booked on"
        actions={
          <AccountDialog
            defaultCurrency={baseCurrency}
            onSaved={() => void refresh()}
            trigger={(open) => (
              <Button size="sm" onClick={open}>
                <Plus className="mr-1 h-4 w-4" />
                New account
              </Button>
            )}
          />
        }
      />

      <div className="grid gap-6 lg:grid-cols-[1fr_320px]">
        <div className="overflow-hidden rounded-lg border bg-card shadow-sm">
          <table className="w-full text-sm">
            <thead className="border-b bg-muted/40 text-xs uppercase tracking-wider text-muted-foreground">
              <tr>
                <th className="px-4 py-3 text-left font-medium">Name</th>
                <th className="px-4 py-3 text-left font-medium">Type</th>
                <th className="px-4 py-3 text-left font-medium">Institution</th>
                <th className="px-4 py-3 text-left font-medium">Currency</th>
                <th className="px-4 py-3 text-right font-medium w-32">Actions</th>
              </tr>
            </thead>
            <tbody>
              {accounts.isLoading ? (
                <tr><td colSpan={5} className="px-4 py-8 text-center text-muted-foreground">Loading accounts…</td></tr>
              ) : accounts.isError ? (
                <tr><td colSpan={5} className="px-4 py-8 text-center text-destructive">Accounts could not be loaded.</td></tr>
              ) : rows.length === 0 ? (
                <tr>
                  <td colSpan={5} className="px-4 py-10 text-center text-muted-foreground">
                    <Landmark className="mx-auto mb-2 h-6 w-6" />
                    No accounts yet. Create one for each bank, broker or wallet you use.
                  </td>
                </tr>
              ) : (
                rows.map((account) => (
                  <tr key={account.id} className={cn("border-b last:border-0 hover:bg-muted/30", account.archived && "text-muted-foreground")}>
                    <td className="px-4 py-3 font-medium">
                      {account.name}
                      {account.archived && <span className="ml-2 rounded bg-muted px-1.5 py-0.5 text-xs font-normal">Archived</span>}
                    </td>
                    <td className="px-4 py-3">{ACCOUNT_TYPE_LABELS[account.type]}</td>
                    <td className="px-4 py-3">{account.institution ?? "—"}</td>
                    <td className="px-4 py-3 font-mono">{currencyLabel(account.currency ?? "")}</td>
                    <td className="px-4 py-3">
                      <div className="flex justify-end gap-1">
                        <AccountDialog
                          account={account}
                          defaultCurrency={baseCurrency}
                          onSaved={() => void refresh()}
                          trigger={(open) => (
                            <button onClick={open} className="rounded p-1 text-muted-foreground hover:bg-muted hover:text-foreground" title="Edit account">
                              <Pencil className="h-4 w-4" />
                            </button>
                          )}
                        />
                        <button
                          onClick={() => void toggleArchived(account)}
                          disabled={busyId === account.id}
                          className="rounded p-1 text-muted-foreground hover:bg-muted hover:text-foreground disabled:opacity-50"
                          title={account.archived ? "Restore account" : "Archive account"}
                        >
                          {account.archived ? <ArchiveRestore className="h-4 w-4" /> : <Archive className="h-4 w-4" />}
                        </button>
                        <button
                          onClick={() => void remove(account)}
                          disabled={busyId === account.id}
                          className="rounded p-1 text-muted-foreground hover:bg-destructive/10 hover:text-destructive disabled:opacity-50"
                          title="Delete account (only without transactions)"
                        >
                          <Trash2 className="h-4 w-4" />
                        </button>
                      </div>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        <Card>
          <CardHeader>
            <CardTitle className="text-base">Base currency</CardTitle>
            <CardDescription>All totals and KPIs are converted into this currency using the stored FX rates.</CardDescription>
          </CardHeader>
          <CardContent>
            <Select value={baseCurrency} onValueChange={(value) => void changeBaseCurrency(value as Currency)}>
              <SelectTrigger><SelectValue /></SelectTrigger>
              <SelectContent>
                {CURRENCIES.map((currency) => (
                  <SelectItem key={currency} value={currency}>{currencyLabel(currency)}</SelectItem>
                ))}
              </SelectContent>
            </Select>
          </CardContent>
        </Card>
      </div>

      {message && (
        <p className={cn("mt-4 text-sm", message.kind === "error" ? "text-destructive" : "text-muted-foreground")}>{message.text}</p>
      )}
    </div>
  );
}
