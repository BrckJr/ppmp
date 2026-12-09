import { useState, type ReactNode } from "react";
import { Button } from "./ui/button";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from "./ui/dialog";
import { Input } from "./ui/input";
import { Label } from "./ui/label";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "./ui/select";
import { postApiAccounts, putApiAccountsById } from "../api/generated";
import type { AccountDto, AccountType, Currency } from "../api/generated/types.gen";
import { apiErrorMessage } from "../lib/api-errors";
import { CURRENCIES, currencyLabel } from "../lib/currency";

// eslint-disable-next-line react-refresh/only-export-components
export const ACCOUNT_TYPE_LABELS: Record<AccountType, string> = {
  BROKERAGE: "Brokerage",
  BANK: "Bank account",
  SAVINGS: "Savings",
  CRYPTO_WALLET: "Crypto wallet",
  PENSION: "Pension",
  OTHER: "Other",
};

interface FormState {
  name: string;
  type: AccountType;
  institution: string;
  currency: Currency;
}

/**
 * Creates an account, or edits one when {@code account} is given. The currency is fixed once the account exists;
 * archiving is done from the accounts table.
 */
export function AccountDialog({
  account,
  defaultCurrency,
  trigger,
  onSaved,
}: {
  account?: AccountDto;
  defaultCurrency: Currency;
  trigger: (open: () => void) => ReactNode;
  onSaved: (account: AccountDto) => void;
}) {
  const [open, setOpen] = useState(false);
  const [form, setForm] = useState<FormState>(() => initialForm(account, defaultCurrency));
  const [error, setError] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const isEdit = Boolean(account?.id);
  const canSubmit = form.name.trim().length > 0 && form.name.trim().length <= 100 && form.institution.trim().length <= 100;
  const set = <K extends keyof FormState>(key: K, value: FormState[K]) => setForm((current) => ({ ...current, [key]: value }));

  function openDialog() {
    setForm(initialForm(account, defaultCurrency));
    setError(null);
    setOpen(true);
  }

  async function handleSubmit() {
    if (!canSubmit || isSubmitting) return;
    setIsSubmitting(true);
    setError(null);
    const body: AccountDto = {
      name: form.name.trim(),
      type: form.type,
      institution: form.institution.trim() || undefined,
      currency: form.currency,
      archived: account?.archived ?? false,
    };
    try {
      const result = isEdit
        ? await putApiAccountsById({ path: { id: account!.id! }, body })
        : await postApiAccounts({ body });
      if (result.error || !result.data) throw result.error;
      onSaved(result.data);
      setOpen(false);
    } catch (err) {
      setError(apiErrorMessage(err, "The account could not be saved."));
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      {trigger(openDialog)}
      <DialogContent className="sm:max-w-lg">
        <DialogHeader>
          <DialogTitle>{isEdit ? "Edit account" : "New account"}</DialogTitle>
          <DialogDescription>
            Accounts group your transactions by bank, broker or wallet. Later, bank and broker connections attach here.
          </DialogDescription>
        </DialogHeader>

        <div className="grid gap-4 py-2">
          <div className="grid gap-2">
            <Label htmlFor="account-name">Name</Label>
            <Input id="account-name" maxLength={100} placeholder="e.g. Main brokerage" value={form.name} onChange={(e) => set("name", e.target.value)} />
          </div>
          <div className="grid gap-4 sm:grid-cols-2">
            <div className="grid gap-2">
              <Label htmlFor="account-type">Type</Label>
              <Select value={form.type} onValueChange={(value) => set("type", value as AccountType)}>
                <SelectTrigger id="account-type"><SelectValue /></SelectTrigger>
                <SelectContent>
                  {(Object.keys(ACCOUNT_TYPE_LABELS) as AccountType[]).map((type) => (
                    <SelectItem key={type} value={type}>{ACCOUNT_TYPE_LABELS[type]}</SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="grid gap-2">
              <Label htmlFor="account-currency">Currency</Label>
              <Select value={form.currency} onValueChange={(value) => set("currency", value as Currency)} disabled={isEdit}>
                <SelectTrigger id="account-currency"><SelectValue /></SelectTrigger>
                <SelectContent>
                  {CURRENCIES.map((currency) => (
                    <SelectItem key={currency} value={currency}>{currencyLabel(currency)}</SelectItem>
                  ))}
                </SelectContent>
              </Select>
              {isEdit && <p className="text-xs text-muted-foreground">The currency cannot be changed.</p>}
            </div>
          </div>
          <div className="grid gap-2">
            <Label htmlFor="account-institution">Institution (optional)</Label>
            <Input id="account-institution" maxLength={100} placeholder="e.g. Example Bank" value={form.institution} onChange={(e) => set("institution", e.target.value)} />
          </div>
          {error && <p className="text-sm text-destructive">{error}</p>}
        </div>

        <DialogFooter>
          <Button variant="outline" onClick={() => setOpen(false)} disabled={isSubmitting}>Cancel</Button>
          <Button onClick={handleSubmit} disabled={!canSubmit || isSubmitting}>
            {isSubmitting ? "Saving…" : isEdit ? "Save" : "Create account"}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}

function initialForm(account: AccountDto | undefined, defaultCurrency: Currency): FormState {
  return {
    name: account?.name ?? "",
    type: account?.type ?? "BROKERAGE",
    institution: account?.institution ?? "",
    currency: account?.currency ?? defaultCurrency,
  };
}
