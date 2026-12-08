# CLAUDE.md

## Commands

- **Backend dev server (live reload):** `./mvn quarkus:dev`
- **Backend tests:** `./mvn test` (or `./mvn verify` for integration tests)
- **Backend compile & static checks:** `./mvn test-compile`
- **Frontend dev server:** `cd frontend && npm run dev`
- **Frontend build & typecheck:** `cd frontend && npm run build`
- **Frontend lint & tests:** `cd frontend && npm run lint && npm test`

Always run `./mvn test` after backend changes and `npm run build && npm run lint` after frontend changes before
finishing.

## Architecture

- `backend/src/main/java/.../ingestion/` — Contains the backend logic split up in a layer architecture with clear
  separation of concerns. Do not modify the layer architecture itself, you may only suggest improvements within the
  general setup of the architecture.
- `database/` — Versioned schema migrations (Liquibase); never modify already-applied migration files. It also contains
  instructions on how to spin up a local database for local deployment and test purposes.
- `frontend/react/` — React + TypeScript UI, charts, and generated API client.

## Financial & Precision Rules (Java + TypeScript)

- **Monetary & Quantity Types:** Use `java.math.BigDecimal` (with explicit `MathContext` / `RoundingMode.HALF_EVEN`) for
  cash, share quantities, prices, and cost basis; map to `NUMERIC(19, 6)` (or `NUMERIC(19, 4)`) in PostgreSQL—never
  `DOUBLE PRECISION` for ledger amounts.
- **Risk & Matrix Math:** Use `double` / `double[]` inside `backend/` for statistical calculations (volatility,
  covariance, VaR).
- **API Serialization:** Serialize `BigDecimal` values as strings or explicit decimal numbers in JSON DTOs; never
  silently coerce into imprecise JS floats for ledger display.

## Cloud & Supabase Readiness (Local Now, Cloud Later)

- **Standard PostgreSQL First:** Use standard PostgreSQL SQL and Liquibase migrations locally (via Quarkus Dev Services
  or local Docker) so the database moves cleanly to Supabase Postgres without vendor lock-in.
- **Config via Quarkus Profiles:** Keep all environment-specific settings in `application.properties` using `%dev` and
  `%prod` profiles backed by environment variables (`${DB_URL}`, `${SUPABASE_JWT_SECRET}`,
  `${MARKET_DATA_API_KEY}`)—never hardcode localhost URLs or secrets in Java or React code.
- **Auth & Storage Abstraction:** Isolate authentication (e.g., JWT verification) and file storage behind interfaces so
  swapping local dev auth/storage for Supabase Auth/Storage and GCP Cloud Run requires only configuration/adapter
  changes.
- **Stateless Backend:** Keep Quarkus endpoints stateless (no local disk session state) so the container deploys cleanly
  to Google Cloud Run.

Focus on the development for local deployment now. I may migrate to the Cloud later on, so keep this in mind.

## Development Rules

Backend:

- In the backend, use generalization in Base files whenever possible to make use of polymorphism and further Java best
  practices like subclasses etc.
- Use clear contracts for the API between backend and frontend.
- Use a uniform style regarding method annotations, which Java libraries to use etc. You shall take the current status
  as guideline, only change the used annotations if you think it is really necessary.
- Generate tests for every bigger logic change in the persistence and domain layer. Tests in the common, app and api
  layer are not necessarily needed.

Frontend:

- Implement the React application for usage on a laptop for now. Extension for a smartphone application shall be
  possible later on.

Database:

- Keep the database tables with a clear separation of concerns. Only link them via PK and FK if necessary.

Documentation:

- In the docs folder, keep documentation of the major updates you did. Only write the documentation after you wrote the
  actual code and all tests were passed successfully. Keep the documentation precise but make sure it is understandable
  afterwards, what was done.

Safety:

- Make the application safe right from the start. This application may be used as a freely available app soon, therefore
  the user data has to be safe as well as the login procedure.

## Workflow

- For non-trivial changes touching schemas or risk methodology, outline the plan and affected files before editing.
- Keep diffs focused on the requested feature; do not refactor unrelated modules in the same change.
- Use short-lived feature branches for development of new features with a understandable naming convention.