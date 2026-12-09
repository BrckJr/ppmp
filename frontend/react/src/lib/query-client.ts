import { QueryClient } from "@tanstack/react-query";

export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      refetchOnWindowFocus: false,
      // 4xx answers (e.g. 404 for missing data, 401 for an expired session) will not change by retrying
      retry: (failureCount, error) => failureCount < 2 && !isClientError(error),
    },
  },
});

function isClientError(error: unknown): boolean {
  const status = (error as { response?: { status?: number }; status?: number })?.response?.status ?? (error as { status?: number })?.status;
  return typeof status === "number" && status >= 400 && status < 500;
}

/** Shared query keys of data used on several pages. */
export const ACCOUNTS_QUERY_KEY = ["accounts"] as const;

/** Queries derived from transactions, prices and FX rates; refresh them after any of these change. */
const PORTFOLIO_QUERY_KEYS = [["transactions"], ["transactionMetrics"], ["dashboard"], ["holdings"], ["holding"], ["performance"], ["risk"]];

export function invalidatePortfolioQueries() {
  for (const queryKey of PORTFOLIO_QUERY_KEYS) {
    void queryClient.invalidateQueries({ queryKey });
  }
}
