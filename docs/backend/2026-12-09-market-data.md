# Market data, user roles and private instruments (2026-12-09)

Branch: `feature/market-data` · Migration: `database/liquibase/changeset_02`

## Why

Before this change, prices could not enter the system (no endpoint, no import), so holdings never had a market
value. In addition, every authenticated user could create instruments that all other users saw (shared master
data writable by anyone). FX rates did not exist, so positions in different currencies could not be added up.

## What changed

### Instruments are global or private
- `instrument.owner_user_uuid` (nullable FK to `user`, `ON DELETE CASCADE`):
  - `NULL` → **global** instrument (shared master data). Visible to everyone, created/maintained by admins only.
  - set → **private** instrument. Visible to and maintained by its owner only; for everyone else it does not exist
    (404 / "unknown instrument").
- Ticker/ISIN uniqueness is per scope (partial unique indexes `uq_instrument_global_*` / `uq_instrument_private_*`).
  The service additionally forbids a private instrument that duplicates a global ticker/ISIN.
- Ticker length widened from 10 to 20 characters (exchange-suffixed symbols such as `VWCE.DE`).
- `POST /api/instruments` creates a private instrument unless `shared: true` is sent (admins only, else 403).
- Visibility is enforced in the domain services (`InstrumentService`, `InstrumentPriceService`, `TransactionService`,
  `WatchlistService`): instruments of other users are treated as unknown.
- `PortfolioService` now keys positions by instrument id instead of ticker (tickers are only unique per scope), and
  loads prices per held instrument instead of the whole price table.

### User roles
- `user.user_role` (`USER` | `ADMIN`, default `USER`, check constraint). Roles are **only granted in the database**;
  the column is not updatable through the application.
- At login the role is written into the session JWT as group `admin`. `CurrentUser.actor()` turns the token into a
  domain `Actor`; the domain throws `AccessDeniedException`, the app layer answers 403.
- A role change takes effect at the next login (the session token is valid for up to 8 h).
- Grant admin: `UPDATE ppmp."user" SET user_role = 'ADMIN' WHERE username = '<name>';` then sign in again.

### Prices
- `instrument_prices` price columns widened from `numeric(15,4)` to `numeric(19,6)`.
- `POST /api/instruments/{id}/prices/import` – up to 20 000 daily quotes per request (`date` + `close` required;
  open/high/low default to the close, volume to 0). Existing days are replaced (upsert); all rows are validated
  before anything is written. Prices are stored in the instrument's currency. Global instruments: admins only;
  private instruments: owner only.
- Price reads (`/prices`, `/prices/latest`) follow the instrument's visibility.

### FX rates
- New table `fx_rate` (`base_currency`, `quote_currency`, `rate_date`, `rate numeric(19,10)`, `source`), unique per
  pair and day, `rate > 0`, `base <> quote`. Meaning: 1 base = rate quote.
- `FxRateTable` resolves rates directly, inversely, or as cross rate via one intermediate currency, using the latest
  rate on or before the requested day (or the earliest stored rate for days before the first rate).
- Endpoints (`/api/market-data`): `GET /fx-rates?base&quote&from&to`, `GET /fx-rates/latest`,
  `POST /fx-rates/import` (admins only, upsert, max. 20 000 rows).
- `Currency` gained `GBP`, `CHF` and an ISO mapping (`YEN` ↔ `JPY`, the enum name stays for stored data).

### Market data provider (extension point)
- `MarketDataProvider` (domain port) with `NoMarketDataProvider` as `@DefaultBean`. A real adapter (REST API of a data
  vendor) only needs to implement the interface as a CDI bean.
- `MarketDataSyncService` (`POST /api/market-data/sync`, admins only) pulls missing days for all global instruments
  (first sync: 5 years) and EUR-based FX rates; failures per instrument are collected, not fatal.
- `GET /api/market-data/status` tells the UI whether a provider is configured.

### Frontend
- New page **Market Data** (`/market-data`): instrument list with scope badge and latest close, "New instrument"
  dialog (admins can mark it shared), CSV import for prices (per instrument) and FX rates (admins), provider status
  and sync button (admins).
- `lib/csv.ts` parses CSV client-side (`,` or `;` separator, decimal comma with `;`, ISO or `dd.mm.yyyy` dates).
- TanStack Query introduced (`lib/query-client.ts`); the cache is cleared on login/logout so no data of a previous
  user is ever shown.

## Verification
- Domain tests: `InstrumentServiceTest`, `InstrumentPriceServiceTest`, `FxRateTableTest`, `FxServiceTest`,
  `MarketDataSyncServiceTest`, plus visibility regressions in `TransactionServiceTest`, `WatchlistServiceTest`,
  `PortfolioServiceTest`.
- Migration applied on top of a database migrated with `main` and filled with data: existing users became `USER`,
  existing instruments global, prices kept their values; all new constraints reject invalid rows.
- End-to-end smoke test against the running backend (34 checks: roles, visibility, imports, validation, 401/403/404).
