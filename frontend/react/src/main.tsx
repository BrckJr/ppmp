import React from "react";
import ReactDOM from "react-dom/client";
import { BrowserRouter, Routes, Route } from "react-router-dom";
import { QueryClientProvider } from "@tanstack/react-query";
import RootLayout from "./routes/__root";
import DashboardPage from "./routes/dashboard";
import WatchlistPage from "./routes/watchlist";
import TransactionsPage from "./routes/transactions";
import RiskPage from "./routes/risk";
import PerformancePage from "./routes/performance";
import HoldingsPage from "./routes/holdings";
import HoldingsTickerPage from "./routes/holdings_ticker";
import LoginPage from "./routes/login";
import MarketDataPage from "./routes/market-data";
import AccountsPage from "./routes/accounts";
import { AuthProvider } from "./lib/auth";
import { queryClient } from "./lib/query-client";
import "./lib/api-client";
import "./styles.css";

const rootElement = document.getElementById("root");
if (!rootElement) {
  throw new Error("Root element #root not found");
}

ReactDOM.createRoot(rootElement).render(
  <React.StrictMode>
    <QueryClientProvider client={queryClient}>
    <BrowserRouter>
      <AuthProvider>
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route element={<RootLayout />}>
          <Route path="/" element={<DashboardPage />} />
          <Route path="/watchlist" element={<WatchlistPage />} />
          <Route path="/market-data" element={<MarketDataPage />} />
          <Route path="/transactions" element={<TransactionsPage />} />
          <Route path="/accounts" element={<AccountsPage />} />
          <Route path="/risk" element={<RiskPage />} />
          <Route path="/performance" element={<PerformancePage />} />
          <Route path="/holdings">
            <Route index element={<HoldingsPage />} />
            <Route path=":ticker" element={<HoldingsTickerPage />} />
          </Route>
        </Route>
        <Route path="*" element={<div className="p-8">Page Not Found</div>} />
      </Routes>
      </AuthProvider>
    </BrowserRouter>
    </QueryClientProvider>
  </React.StrictMode>
);