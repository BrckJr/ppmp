import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Plus } from "lucide-react";
import { Button } from "./ui/button";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from "./ui/dialog";
import { Input } from "./ui/input";
import { Label } from "./ui/label";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "./ui/select";
import { formatCurrencyPrecise } from "../lib/portfolio-data";
import { getApiAccounts, postApiTransactions } from "../api/generated";
import type { AccountDto, Currency, TransactionDto, TransactionType } from "../api/generated/types.gen";
import { apiErrorMessage } from "../lib/api-errors";
import { useAuth } from "../lib/auth";
import { CURRENCIES, currencyLabel, isoCurrency } from "../lib/currency";
import { ACCOUNTS_QUERY_KEY } from "../lib/query-client";

const NO_ACCOUNT = "__none__";

type TransactionDraft = {
  type: TransactionType;
  date: string;
  ticker: string;
  shares: string;
  price: string;
  amount: string;
  fee: string;
  tax: string;
  comment: string;
  currency: Currency;
  accountId: string;
};

const TYPE_LABELS: Record<TransactionType, string> = {
  BUY: "Buy",
  SELL: "Sell",
  DIVIDEND: "Dividend",
  DEPOSIT: "Deposit",
  WITHDRAWAL: "Withdrawal",
};

function todayIsoDate() {
  return new Date().toISOString().slice(0, 10);
}

function createDraft(type: TransactionType, currency: Currency, accountId = NO_ACCOUNT): TransactionDraft {
  return {
    type,
    date: todayIsoDate(),
    ticker: "",
    shares: "",
    price: "",
    amount: "",
    fee: "",
    tax: "",
    comment: "",
    currency,
    accountId,
  };
}

function parseNumber(value: string) {
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : 0;
}

function isSecurityTransaction(type: TransactionType) {
  return type === "BUY" || type === "SELL" || type === "DIVIDEND";
}

function isTrade(type: TransactionType) {
  return type === "BUY" || type === "SELL";
}

/** Cash leaves the account on buys and withdrawals (incl. costs), and arrives net of costs otherwise. */
function cashImpact(type: TransactionType, gross: number, costs: number) {
  return type === "BUY" || type === "WITHDRAWAL" ? -(gross + costs) : gross - costs;
}

export function TransactionDialog({ onCreate }: { onCreate: () => void }) {
  const { user } = useAuth();
  const baseCurrency = (user?.baseCurrency ?? "EUR") as Currency;
  const [open, setOpen] = useState(false);
  const [draft, setDraft] = useState<TransactionDraft>(() => createDraft("BUY", baseCurrency));
  const [error, setError] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const accounts = useQuery({
    queryKey: ACCOUNTS_QUERY_KEY,
    queryFn: async () => (await getApiAccounts({ throwOnError: true })).data,
    enabled: open,
  });
  const activeAccounts = (accounts.data ?? []).filter((account) => !account.archived);

  const grossAmount = isTrade(draft.type) ? parseNumber(draft.shares) * parseNumber(draft.price) : parseNumber(draft.amount);
  const fee = parseNumber(draft.fee);
  const tax = parseNumber(draft.tax);
  const costsValid = fee >= 0 && tax >= 0;
  const netCash = cashImpact(draft.type, grossAmount, fee + tax);
  const format = (value: number) => formatCurrencyPrecise(value, isoCurrency(draft.currency));

  const canSubmit =
    Boolean(draft.date) &&
    costsValid &&
    draft.comment.length <= 255 &&
    (!isSecurityTransaction(draft.type) || draft.ticker.trim().length > 0) &&
    (!isTrade(draft.type)
      ? parseNumber(draft.amount) > 0
      : parseNumber(draft.shares) > 0 && parseNumber(draft.price) > 0);

  const set = <K extends keyof TransactionDraft>(key: K, value: TransactionDraft[K]) =>
    setDraft((prev) => ({ ...prev, [key]: value }));

  function openDialog() {
    setDraft(createDraft("BUY", baseCurrency));
    setError(null);
    setOpen(true);
  }

  function updateType(type: TransactionType) {
    setDraft((prev) => ({ ...createDraft(type, prev.currency, prev.accountId), date: prev.date }));
  }

  function updateAccount(accountId: string) {
    // Default the currency to the account's currency; it can still be changed afterwards
    const account = activeAccounts.find((candidate: AccountDto) => candidate.id === accountId);
    setDraft((prev) => ({ ...prev, accountId, currency: account?.currency ?? prev.currency }));
  }

  async function handleSubmit() {
    if (!canSubmit || isSubmitting) return;

    const payload: TransactionDto = {
      timestamp: new Date(draft.date).toISOString(),
      type: draft.type,
      currency: draft.currency,
      grossAmount,
      fee: fee > 0 ? fee : undefined,
      tax: tax > 0 ? tax : undefined,
      comment: draft.comment.trim() || undefined,
      accountId: draft.accountId === NO_ACCOUNT ? undefined : draft.accountId,
    };
    if (isSecurityTransaction(draft.type)) {
      payload.ticker = draft.ticker.trim().toUpperCase();
    }
    if (isTrade(draft.type)) {
      payload.quantity = parseNumber(draft.shares);
      payload.unitPrice = parseNumber(draft.price);
    }

    setIsSubmitting(true);
    setError(null);
    try {
      const { error: apiError } = await postApiTransactions({ body: payload });
      if (apiError) throw apiError;
      onCreate();
      setOpen(false);
    } catch (err) {
      setError(apiErrorMessage(err, "The transaction could not be created."));
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <Button size="sm" onClick={openDialog}>
        <Plus className="mr-1 h-4 w-4" />
        New transaction
      </Button>

      <DialogContent className="sm:max-w-2xl">
        <DialogHeader>
          <DialogTitle>New transaction</DialogTitle>
          <DialogDescription>
            Choose the transaction type first. The form below updates to show only the relevant fields.
          </DialogDescription>
        </DialogHeader>

        <div className="grid gap-5 py-2">
          <div className="grid gap-4 sm:grid-cols-2">
            <div className="grid gap-2">
              <Label htmlFor="tx-type">Transaction type</Label>
              <Select value={draft.type} onValueChange={(value) => updateType(value as TransactionType)}>
                <SelectTrigger id="tx-type">
                  <SelectValue placeholder="Select a transaction type" />
                </SelectTrigger>
                <SelectContent>
                  {(Object.keys(TYPE_LABELS) as TransactionType[]).map((type) => (
                    <SelectItem key={type} value={type}>
                      {TYPE_LABELS[type]}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="grid gap-2">
              <Label htmlFor="tx-account">Account</Label>
              <Select value={draft.accountId} onValueChange={updateAccount}>
                <SelectTrigger id="tx-account">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value={NO_ACCOUNT}>No account</SelectItem>
                  {activeAccounts.map((account) => (
                    <SelectItem key={account.id} value={account.id!}>
                      {account.name}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <div className="grid gap-2">
              <Label htmlFor="tx-date">Date</Label>
              <Input id="tx-date" type="date" value={draft.date} onChange={(event) => set("date", event.target.value)} />
            </div>
            <div className="grid gap-2">
              <Label htmlFor="tx-currency">Currency</Label>
              <Select value={draft.currency} onValueChange={(value) => set("currency", value as Currency)}>
                <SelectTrigger id="tx-currency">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {CURRENCIES.map((currency) => (
                    <SelectItem key={currency} value={currency}>
                      {currencyLabel(currency)}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>

          {isSecurityTransaction(draft.type) && (
            <div className="grid gap-2">
              <Label htmlFor="tx-ticker">Ticker</Label>
              <Input
                id="tx-ticker"
                placeholder="e.g. AAPL"
                value={draft.ticker}
                onChange={(event) => set("ticker", event.target.value.toUpperCase())}
              />
            </div>
          )}

          {isTrade(draft.type) ? (
            <div className="grid gap-4 sm:grid-cols-2">
              <div className="grid gap-2">
                <Label htmlFor="tx-shares">Shares</Label>
                <Input id="tx-shares" type="number" min="0" step="any" placeholder="0" value={draft.shares} onChange={(event) => set("shares", event.target.value)} />
              </div>
              <div className="grid gap-2">
                <Label htmlFor="tx-price">Price per share</Label>
                <Input id="tx-price" type="number" min="0" step="any" placeholder="0.00" value={draft.price} onChange={(event) => set("price", event.target.value)} />
              </div>
            </div>
          ) : (
            <div className="grid gap-2 sm:max-w-xs">
              <Label htmlFor="tx-amount">{draft.type === "DIVIDEND" ? "Gross dividend" : "Amount"}</Label>
              <Input id="tx-amount" type="number" min="0" step="any" placeholder="0.00" value={draft.amount} onChange={(event) => set("amount", event.target.value)} />
            </div>
          )}

          <div className="grid gap-4 sm:grid-cols-2">
            <div className="grid gap-2">
              <Label htmlFor="tx-fee">Fees (optional)</Label>
              <Input id="tx-fee" type="number" min="0" step="any" placeholder="0.00" value={draft.fee} onChange={(event) => set("fee", event.target.value)} />
            </div>
            <div className="grid gap-2">
              <Label htmlFor="tx-tax">{draft.type === "BUY" ? "Transaction tax (optional)" : "Withholding tax (optional)"}</Label>
              <Input id="tx-tax" type="number" min="0" step="any" placeholder="0.00" value={draft.tax} onChange={(event) => set("tax", event.target.value)} />
            </div>
          </div>

          <div className="grid gap-2">
            <Label htmlFor="tx-comment">Comment (optional)</Label>
            <Input id="tx-comment" maxLength={255} value={draft.comment} onChange={(event) => set("comment", event.target.value)} />
          </div>

          <div className="grid gap-1 rounded-md border bg-muted/40 px-3 py-2 text-sm tabular-nums">
            <div className="flex justify-between text-muted-foreground">
              <span>Gross amount</span>
              <span>{format(grossAmount)}</span>
            </div>
            <div className="flex justify-between font-medium">
              <span>Cash impact incl. fees and taxes</span>
              <span>{format(netCash)}</span>
            </div>
          </div>

          {!costsValid && <p className="text-sm text-destructive">Fees and taxes cannot be negative.</p>}
          {error && <p className="text-sm text-destructive">{error}</p>}
        </div>

        <DialogFooter>
          <Button variant="outline" onClick={() => setOpen(false)} disabled={isSubmitting}>
            Cancel
          </Button>
          <Button onClick={handleSubmit} disabled={!canSubmit || isSubmitting}>
            {isSubmitting ? "Creating…" : "Create transaction"}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
