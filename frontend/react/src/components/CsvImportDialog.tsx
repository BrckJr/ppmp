import { useMemo, useState, type ReactNode } from "react";
import { Upload } from "lucide-react";
import { Button } from "./ui/button";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from "./ui/dialog";
import { Label } from "./ui/label";
import { Textarea } from "./ui/textarea";
import type { ImportResultDto } from "../api/generated/types.gen";
import type { CsvParseResult } from "../lib/csv";
import { apiErrorMessage } from "../lib/api-errors";

const MAX_FILE_BYTES = 5 * 1024 * 1024;
const MAX_ROWS = 20000;

interface CsvImportDialogProps<T> {
  trigger: (open: () => void) => ReactNode;
  title: string;
  description: string;
  example: string;
  parse: (text: string) => CsvParseResult<T>;
  submit: (rows: T[]) => Promise<ImportResultDto>;
  onImported: (result: ImportResultDto) => void;
}

/** Paste or upload CSV, preview the parse result, then send all rows in one request. */
export function CsvImportDialog<T>({ trigger, title, description, example, parse, submit, onImported }: CsvImportDialogProps<T>) {
  const [open, setOpen] = useState(false);
  const [text, setText] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const parsed = useMemo(() => (text.trim() ? parse(text) : null), [text, parse]);
  const tooMany = (parsed?.rows.length ?? 0) > MAX_ROWS;
  const canSubmit = !!parsed && parsed.rows.length > 0 && parsed.errors.length === 0 && !tooMany;

  function openDialog() {
    setText("");
    setError(null);
    setOpen(true);
  }

  async function loadFile(file: File | undefined) {
    if (!file) return;
    if (file.size > MAX_FILE_BYTES) {
      setError("The file is larger than 5 MB.");
      return;
    }
    setError(null);
    setText(await file.text());
  }

  async function handleSubmit() {
    if (!canSubmit || !parsed || isSubmitting) return;
    setIsSubmitting(true);
    setError(null);
    try {
      onImported(await submit(parsed.rows));
      setOpen(false);
    } catch (err) {
      setError(apiErrorMessage(err, "The import failed. Nothing was stored."));
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      {trigger(openDialog)}
      <DialogContent className="sm:max-w-2xl">
        <DialogHeader>
          <DialogTitle>{title}</DialogTitle>
          <DialogDescription>{description}</DialogDescription>
        </DialogHeader>

        <div className="grid gap-3 py-2">
          <div className="flex items-center justify-between">
            <Label htmlFor="csv-text">CSV content</Label>
            <label className="inline-flex cursor-pointer items-center gap-1 text-sm text-primary hover:underline">
              <Upload className="h-4 w-4" />
              Choose file
              <input type="file" accept=".csv,text/csv,text/plain" className="hidden" onChange={(e) => void loadFile(e.target.files?.[0])} />
            </label>
          </div>
          <Textarea id="csv-text" className="h-48 font-mono text-xs" placeholder={example} value={text} onChange={(e) => setText(e.target.value)} />
          {parsed && (
            <div className="text-sm">
              <p className={parsed.errors.length || tooMany ? "text-destructive" : "text-muted-foreground"}>
                {parsed.rows.length} valid row{parsed.rows.length === 1 ? "" : "s"}
                {parsed.errors.length > 0 && `, ${parsed.errors.length} problem${parsed.errors.length === 1 ? "" : "s"} — fix them before importing`}
                {tooMany && ` — at most ${MAX_ROWS} rows per import`}
              </p>
              {parsed.errors.length > 0 && (
                <ul className="mt-1 list-inside list-disc text-xs text-destructive">
                  {parsed.errors.map((message) => <li key={message}>{message}</li>)}
                </ul>
              )}
            </div>
          )}
          {error && <p className="text-sm text-destructive">{error}</p>}
        </div>

        <DialogFooter>
          <Button variant="outline" onClick={() => setOpen(false)} disabled={isSubmitting}>Cancel</Button>
          <Button onClick={handleSubmit} disabled={!canSubmit || isSubmitting}>
            {isSubmitting ? "Importing…" : `Import ${parsed?.rows.length ?? 0} rows`}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
