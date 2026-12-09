import { useState } from "react";
import { Plus } from "lucide-react";
import { Button } from "./ui/button";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from "./ui/dialog";
import { Input } from "./ui/input";
import { Label } from "./ui/label";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "./ui/select";
import { postApiInstruments } from "../api/generated";
import type { InstrumentDto } from "../api/generated/types.gen";
import { apiErrorMessage } from "../lib/api-errors";

const TYPES = [
  { value: "STOCK", label: "Stock" },
  { value: "ETF", label: "ETF" },
  { value: "BOND", label: "Bond" },
  { value: "CRYPTO", label: "Crypto" },
  { value: "CASH", label: "Cash-like" },
];
const CURRENCIES = ["EUR", "USD", "GBP", "CHF", "JPY"];
const REGIONS = [
  { value: "US", label: "US" },
  { value: "EUROPE", label: "Europe" },
  { value: "ASIA", label: "Asia" },
  { value: "EMERGING_MARKETS", label: "Emerging markets" },
];
const SECTORS = [
  { value: "TECHNOLOGY", label: "Technology" },
  { value: "HEALTHCARE", label: "Healthcare" },
  { value: "INDUSTRIALS", label: "Industrials" },
  { value: "FINANCIALS", label: "Financials" },
  { value: "ENERGY", label: "Energy" },
  { value: "CONSUMER", label: "Consumer" },
];
const NONE = "__none__";

interface FormState {
  ticker: string;
  name: string;
  type: string;
  currency: string;
  isin: string;
  exchange: string;
  region: string;
  sector: string;
  shared: boolean;
}

const EMPTY: FormState = { ticker: "", name: "", type: "STOCK", currency: "EUR", isin: "", exchange: "", region: NONE, sector: NONE, shared: false };

export function NewInstrumentDialog({ isAdmin, onCreate }: { isAdmin: boolean; onCreate: (instrument: InstrumentDto) => void }) {
  const [open, setOpen] = useState(false);
  const [form, setForm] = useState<FormState>(EMPTY);
  const [error, setError] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const isinValid = form.isin.trim() === "" || /^[A-Za-z]{2}[A-Za-z0-9]{9}\d$/.test(form.isin.trim());
  const canSubmit = form.ticker.trim().length > 0 && isinValid;
  const set = <K extends keyof FormState>(key: K, value: FormState[K]) => setForm((current) => ({ ...current, [key]: value }));

  function openDialog() {
    setForm(EMPTY);
    setError(null);
    setOpen(true);
  }

  async function handleSubmit() {
    if (!canSubmit || isSubmitting) return;
    setIsSubmitting(true);
    setError(null);
    try {
      const { data, error: apiError } = await postApiInstruments({
        body: {
          ticker: form.ticker.trim(),
          name: form.name.trim() || undefined,
          type: form.type,
          currency: form.currency,
          isin: form.isin.trim() || undefined,
          exchange: form.exchange.trim() || undefined,
          region: form.region === NONE ? undefined : form.region,
          sector: form.sector === NONE ? undefined : form.sector,
          shared: isAdmin && form.shared,
        },
      });
      if (apiError || !data) {
        setError(apiErrorMessage(apiError, "Failed to create the instrument. Do the ticker or ISIN already exist?"));
        return;
      }
      onCreate(data);
      setOpen(false);
    } catch (err) {
      setError(apiErrorMessage(err, "Failed to create the instrument. Please try again."));
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <Button size="sm" onClick={openDialog}>
        <Plus className="mr-1 h-4 w-4" />
        New instrument
      </Button>

      <DialogContent className="sm:max-w-xl">
        <DialogHeader>
          <DialogTitle>New instrument</DialogTitle>
          <DialogDescription>
            {isAdmin
              ? "Shared instruments are visible to every user; private ones only to you."
              : "The instrument is private: only you can see it and maintain its prices."}
          </DialogDescription>
        </DialogHeader>

        <div className="grid grid-cols-2 gap-4 py-2">
          <div className="grid gap-2">
            <Label htmlFor="ins-ticker">Ticker / symbol</Label>
            <Input id="ins-ticker" maxLength={20} placeholder="e.g. VWCE" value={form.ticker} onChange={(e) => set("ticker", e.target.value)} autoFocus />
          </div>
          <div className="grid gap-2">
            <Label htmlFor="ins-name">Name</Label>
            <Input id="ins-name" maxLength={100} placeholder="e.g. Vanguard FTSE All-World" value={form.name} onChange={(e) => set("name", e.target.value)} />
          </div>
          <div className="grid gap-2">
            <Label>Type</Label>
            <Select value={form.type} onValueChange={(value) => set("type", value)}>
              <SelectTrigger><SelectValue /></SelectTrigger>
              <SelectContent>
                {TYPES.map((type) => <SelectItem key={type.value} value={type.value}>{type.label}</SelectItem>)}
              </SelectContent>
            </Select>
          </div>
          <div className="grid gap-2">
            <Label>Price currency</Label>
            <Select value={form.currency} onValueChange={(value) => set("currency", value)}>
              <SelectTrigger><SelectValue /></SelectTrigger>
              <SelectContent>
                {CURRENCIES.map((currency) => <SelectItem key={currency} value={currency}>{currency}</SelectItem>)}
              </SelectContent>
            </Select>
          </div>
          <div className="grid gap-2">
            <Label htmlFor="ins-isin">ISIN</Label>
            <Input id="ins-isin" maxLength={12} placeholder="optional" value={form.isin} onChange={(e) => set("isin", e.target.value)} />
            {!isinValid && <p className="text-xs text-destructive">An ISIN has 12 characters, e.g. IE00BK5BQT80</p>}
          </div>
          <div className="grid gap-2">
            <Label htmlFor="ins-exchange">Exchange</Label>
            <Input id="ins-exchange" maxLength={100} placeholder="optional, e.g. XETRA" value={form.exchange} onChange={(e) => set("exchange", e.target.value)} />
          </div>
          <div className="grid gap-2">
            <Label>Region</Label>
            <Select value={form.region} onValueChange={(value) => set("region", value)}>
              <SelectTrigger><SelectValue /></SelectTrigger>
              <SelectContent>
                <SelectItem value={NONE}>Not set</SelectItem>
                {REGIONS.map((region) => <SelectItem key={region.value} value={region.value}>{region.label}</SelectItem>)}
              </SelectContent>
            </Select>
          </div>
          <div className="grid gap-2">
            <Label>Sector</Label>
            <Select value={form.sector} onValueChange={(value) => set("sector", value)}>
              <SelectTrigger><SelectValue /></SelectTrigger>
              <SelectContent>
                <SelectItem value={NONE}>Not set</SelectItem>
                {SECTORS.map((sector) => <SelectItem key={sector.value} value={sector.value}>{sector.label}</SelectItem>)}
              </SelectContent>
            </Select>
          </div>
          {isAdmin && (
            <label className="col-span-2 flex items-center gap-2 text-sm">
              <input type="checkbox" className="h-4 w-4 accent-primary" checked={form.shared} onChange={(e) => set("shared", e.target.checked)} />
              Shared instrument (visible to all users, prices maintained by administrators)
            </label>
          )}
          {error && <p className="col-span-2 text-sm text-destructive">{error}</p>}
        </div>

        <DialogFooter>
          <Button variant="outline" onClick={() => setOpen(false)} disabled={isSubmitting}>Cancel</Button>
          <Button onClick={handleSubmit} disabled={!canSubmit || isSubmitting}>{isSubmitting ? "Creating…" : "Create instrument"}</Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
