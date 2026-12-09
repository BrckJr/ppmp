# Portfolio analytics: valuation, dashboard, performance, risk (2026-12-09)

Branch: `feature/portfolio-analytics` (stacked on `feature/accounts`) · No migration

## Why

Dashboard, Performance, Risk and both Holdings pages showed mock data (`lib/portfolio-data.ts`) or zeros: the
`DashboardService`, `PerformanceService` and `RiskService` returned constants, and Performance / Risk were not even
user-scoped. In addition, every user-scoped repository lookup loaded the **whole table** and filtered in Java
(JPAStreamer lambda filters are evaluated in memory), which does not scale and would have made analytics slow.

## Valuation engine (`domain/service/valuation/PortfolioValuationService`)

Replays a user's transactions day by day from the first transaction until today:

- **Positions** are valued at the latest close on or before the day (`instrument_prices`), or at the last trade
  price if that trade is newer (or no price exists yet → warning "valued at the last trade price").
- **Cash** is tracked per currency from `Transaction.cashImpact()` (fees and taxes included).
- **Implicit funding:** if cash in a currency would go negative (buys recorded without deposits), the shortfall is
  treated as an external deposit. Portfolios without recorded deposits therefore still get a correct value and
  return; `netContributions` includes these amounts.
- **FX:** everything is converted into the user's base currency at the rate of each day (`FxRateTable`; before the
  first stored rate the earliest one is used). Currencies without any rate are left out and reported as a warning.
- **Points only on business days** (Mon–Fri); weekend transactions count on the next business day.
- **Time-weighted return:** flows count at the start of the day, `r = V_t / (V_{t-1} + F_t) − 1`; `twrIndex` is the
  cumulative product. Values and flows are `BigDecimal`, returns `double` (statistics, per CLAUDE.md).

Result: `PortfolioValuation` (points, open positions with base-currency value, missing FX currencies, `warnings()`).

## Services on top

| Service | Output |
|---|---|
| `DashboardService` | Value, cumulative TWR %, daily P/L (value change minus flows) and daily return, gain = value − net contributions, annualized TWR (only from 1 year of history, otherwise cumulative), cash, net contributions; value curve of the last 24 months; allocations by asset class (incl. cash), sector and region in % of total value. |
| `PerformanceService` | For `range` (`ONE_M` … `MAX`) and `benchmark`: curve with value, portfolio TWR % and benchmark % since the range start, drawdowns within the range, 6-month (126 business days, min. 21) rolling annualized volatility computed over the full history. |
| `RiskService` | Last 252 daily returns (min. 20, else `sufficientData = false`): annualized volatility, Sharpe ratio (risk-free 2 %), max drawdown (whole history), beta vs benchmark (only days with a benchmark price on both days, min. 20 pairs), historical 1-day VaR 95 % (empirical quantile) in % and as amount, risk label by volatility. |
| `BenchmarkService` | Benchmark levels (adjusted close) from the **global instrument** with the benchmark's ticker: `SP_500` → `^GSPC`, `NASDAQ_100` → `^NDX`, `MSCI_WORLD` → `URTH` (ETF proxy). Admins create these instruments and import prices like any other. |

Pure maths lives in `service/analytics/ReturnStatistics` (mean, sample std, annualization with 252 days, Sharpe,
drawdowns, beta, historical VaR, rolling volatility). Instrument classification (type/sector/region strings → enums)
moved from `PortfolioService` into `model/instrument/InstrumentClassification` and is shared.

## API changes

- `GET /api/performance?range=ONE_Y&benchmark=SP_500` → `PerformanceDto` (now user-scoped; `equityCurve` of
  `PerformancePointDto`, `portfolioReturnPct`, `benchmarkReturnPct`, `benchmarkAvailable`, `currency`, `warnings`).
- `GET /api/risk?benchmark=SP_500` → `RiskMetricsDto` (now user-scoped; nullable figures, `valueAtRisk95Amount`,
  `observations`, `sufficientData`, `riskFreeRatePct`, `benchmarkName`, `warnings`).
- `DashboardDto` gained `currency` and `warnings`.
- Unused `toDomain` methods of the performance / risk mappers were removed.

## Repository performance

`BaseRepositoryImpl` got `where(...)` / `firstWhere(...)` helpers that run a typed JPQL query in the database. Used
for `TransactionRepositoryImpl` and `AccountRepositoryImpl` (`findByUserId`, `findByIdAndUserId`) and all
`InstrumentPriceRepositoryImpl` lookups (range scans on the existing unique index `(instrument_uuid, price_date)`).
Other repositories still use JPAStreamer and can be migrated the same way when needed.

## Frontend

- Dashboard, Performance, Risk, Holdings and Holding detail use the API through TanStack Query; the mock module
  `lib/portfolio-data.ts` and the unused `routes/routes.tsx` constants were deleted. Formatters moved to
  `lib/format.ts` (currency-aware, `YEN` → JPY, `enumLabel`).
- Performance compares the **time-weighted return** with the benchmark in % (comparing absolute values would count
  deposits as performance); range and benchmark selectors map to the API enums.
- Risk shows "—" and an explanation while there is not enough history; VaR is labelled as 1-day.
- Holding detail shows the real price history (`/instruments/{id}/prices?from=`), position figures incl. realized
  gain; the fundamentals card is only rendered once fundamentals data exists.
- `DataWarnings` shows backend data-quality hints. Creating/deleting a transaction invalidates all portfolio queries
  (`invalidatePortfolioQueries`).
- Route-level code splitting (`routes/lazy-pages.ts`, `Suspense` around the layout outlet): the 940 kB single bundle
  is split; the largest chunk is now the shared chart library (~275 kB).

## Verification

- `mvn -f backend/pom.xml clean verify`: 76 domain + 3 app tests. New: `ReturnStatisticsTest`,
  `PortfolioValuationServiceTest` (TWR with flows, implicit funding, FX + missing FX, weekends, empty),
  `DashboardServiceTest`, `PerformanceServiceTest`, `RiskServiceTest`; fixtures `testsupport/AnalyticsFixture`,
  `PricePath`.
- End-to-end smoke test against Postgres (34 checks): a portfolio fully invested in a stock that moves like `^GSPC`
  has the same return as the benchmark and beta 1; values, allocations and per-user isolation (empty analytics /
  404 for another user) verified; earlier smoke suites still pass.
- `npm run build && npm run lint` clean.

## Follow-ups

- Cash per account and account filter for analytics.
- Daily price sync from a real provider (`MarketDataProvider`) so valuations stay current without manual imports.
- Caching of the valuation per user if histories grow large (currently computed per request).
