import { lazy } from "react";

// Pages are loaded on demand so the first load only fetches the shell and the current page
export const DashboardPage = lazy(() => import("./dashboard"));
export const WatchlistPage = lazy(() => import("./watchlist"));
export const TransactionsPage = lazy(() => import("./transactions"));
export const AccountsPage = lazy(() => import("./accounts"));
export const RiskPage = lazy(() => import("./risk"));
export const PerformancePage = lazy(() => import("./performance"));
export const HoldingsPage = lazy(() => import("./holdings"));
export const HoldingsTickerPage = lazy(() => import("./holdings_ticker"));
export const MarketDataPage = lazy(() => import("./market-data"));
