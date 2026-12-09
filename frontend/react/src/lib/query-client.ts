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
