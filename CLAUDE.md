# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

ppmp is a personal portfolio management platform: a Quarkus backend (Java 21, multi-module Maven), a React + TypeScript
SPA, and PostgreSQL with Liquibase migrations. The deployment target is GCP Cloud Run + Cloud SQL (see
`infrastructure/README.md`).

## Commands

There is no Maven wrapper; use the system `mvn` and point it at the backend aggregator POM.

- **Local database (required for dev mode):** `cd database/docker && docker compose up -d`, then apply migrations from
  `database/`: `mvn compile -Dpostgresdb.url=jdbc:postgresql://localhost:5432/ppmp -Dpostgresdb.user=ppmp-bot -Dpostgresdb.password=secret`
  (the Liquibase update is bound to the `compile` phase). `database/restart_database_clean.sh` resets it.
- **Backend dev server (live reload):** `mvn -f backend/pom.xml quarkus:dev` (serves on `:8080` under `/api`, Swagger UI
  at `/api/q/swagger-ui`)
- **Backend tests:** `mvn -f backend/pom.xml test`; full CI build incl. static checks: `mvn -f backend/pom.xml verify`
- **Single backend test:**
  `mvn -f backend/pom.xml test -pl domain -am -Dtest=WatchlistServiceTest -Dsurefire.failIfNoSpecifiedTests=false`
- **Frontend** (all from `frontend/react`): `npm run dev` (Vite on `:5173`, proxies `/api` to `:8080`), `npm run build`
  (typecheck + build), `npm run lint`. There is no frontend test script yet.
- **Regenerate the frontend API client:** build the backend so it writes the OpenAPI spec to
  `backend/app/target/openapi/`, copy `openapi.json` to `frontend/react/`, then `npm run generate:api`. The output in
  `src/api/generated/` and the spec file are git-ignored, so `npm run build` fails on a fresh checkout until the
  client is generated (CI does the same thing in this order).

Always run `mvn -f backend/pom.xml test` after backend changes and `npm run build && npm run lint` after frontend
changes before finishing.

## Architecture

### Backend modules (`backend/`, package `io.github.brckjr.ppmp`)

Layered architecture. Do not modify the layer architecture itself, you may only suggest improvements within the
general setup of the architecture. Dependency direction:

- `common` holds shared enums (`Currency`, `AssetClass`, `TransactionType`, …) and annotations. It has no dependencies.
- `domain` holds the plain domain models (extending `BaseModel`, which has id/createdAt/updatedAt), the repository
  **interfaces** (extending `BaseRepository<D>`) and the services with the business logic. It depends only on `common`
  and has no JPA or HTTP types.
- `persistence` holds the JPA entities (extending `BaseEntity`), the MapStruct mappers (`BaseMapper<D, E>`, entity ↔
  model) and the repository **implementations** (extending `BaseRepositoryImpl<D, E>`, which uses JPAStreamer and the
  EntityManager). It implements the domain interfaces.
- `api` holds the JAX-RS **interfaces** (`*Api`) with paths, OpenAPI annotations and bean validation, plus the
  DTO records. These interfaces are the backend–frontend contract.
- `app` is the Quarkus application module (`application.properties` lives here). The `*App` classes implement the
  `*Api` interfaces, map DTOs ↔ domain models with `app/**/mapper`, and call the domain services.

Adding a feature therefore usually touches every layer: Liquibase changeset → entity + mapper + repository impl →
domain model + repository interface + service (+ test) → API interface + DTO → App + DTO mapper → regenerated
frontend client.

Conventions visible across the layers:

- Domain services throw `IllegalArgumentException` / `NoSuchElementException`; the `*App` classes translate these
  into `BadRequestException` (400) / `NotFoundException` (404).
- Domain service tests are plain JUnit 5 + AssertJ with hand-written in-memory repository fakes (no Mockito, no
  `@QuarkusTest`). See `domain/src/test/.../watchlist/WatchlistServiceTest.java`.

### Authentication & data isolation

- Login sets a signed HS256 JWT in the HttpOnly, `SameSite=Strict` cookie `ppmp_session`. Every `/api/*` path is
  `authenticated` by default (see the HTTP permissions in `application.properties`). Only login/register/logout and
  health are public.
- The acting user comes **only** from `app/auth/CurrentUser` (the verified token). `*App` classes pass
  `currentUser.id()` into the domain services. No endpoint accepts a user id. Repository lookups are user-scoped
  (`findByUserId`, `findByIdAndUserId`), and another user's resource is answered with 404. New endpoints must follow
  this pattern.
- Passwords are hashed with bcrypt (`PasswordHasher` interface in domain, `BcryptPasswordHasher` in app). Failed
  logins are rate limited in memory by `LoginAttemptLimiter`.
- `PPMP_JWT_SECRET` is required outside the `%dev`/`%test` profiles.

### Frontend (`frontend/react/`)

Vite + React 19 + Tailwind v4, shadcn-style components in `src/components/ui/`, routing with react-router
(`src/routes/`), data fetching with TanStack Query, charts with Recharts. API calls go through the generated hey-api
axios client, configured in `src/lib/api-client.ts`. Requests stay same-origin (the cookie is never read by JS), and
a 401 dispatches the `ppmp:unauthorized` event, which `src/lib/auth.tsx` handles.

### Database (`database/`)

Liquibase YAML changelogs: `liquibase/changelog-master.yaml` → `changeset_NN/changelog-master.yaml` → table files.
Never modify already-applied migration files; add a new changeset instead. Migrations run **before** the new backend
is deployed, so they must be backward compatible (expand/contract). Table docs are in `database/docs/tables.md`.

### CI / deployment (`.github/workflows/`, `infrastructure/`)

PRs run backend `verify`, frontend generate/lint/build, Terraform fmt/validate and Liquibase against a throwaway
Postgres. A push to `main` deploys to DEV. A GitHub Release `vX.Y.Z` promotes the same images to PROD after manual
approval. Terraform (`infrastructure/terraform/`) is applied manually.

## Financial & Precision Rules (Java + TypeScript)

- **Monetary & Quantity Types:** Use `java.math.BigDecimal` (with explicit `MathContext` / `RoundingMode.HALF_EVEN`) for
  cash, share quantities, prices, and cost basis; map to `NUMERIC(19, 6)` (or `NUMERIC(19, 4)`) in PostgreSQL—never
  `DOUBLE PRECISION` for ledger amounts. The domain value types `Money`, `Price`, `Quantity` live in
  `domain/model/shared/`.
- **Risk & Matrix Math:** Use `double` / `double[]` inside `backend/` for statistical calculations (volatility,
  covariance, VaR).
- **API Serialization:** Serialize `BigDecimal` values as strings or explicit decimal numbers in JSON DTOs; never
  silently coerce into imprecise JS floats for ledger display.

## Cloud Readiness (Local Now, Cloud Later)

Focus on the development for local deployment now. I may migrate to the Cloud later on, so keep this in mind.

- **Standard PostgreSQL First:** Use standard PostgreSQL SQL and Liquibase migrations only, so the database stays
  portable between local Docker, Cloud SQL and Supabase.
- **Config via Quarkus Profiles:** Keep environment-specific settings in `application.properties` using `%dev` /
  `%test` / `%prod` profiles backed by environment variables (e.g. `PPMP_JWT_SECRET`, `QUARKUS_DATASOURCE_*` in Cloud
  Run). Never hardcode secrets or environment URLs in Java or React code.
- **Auth & Storage Abstraction:** Isolate authentication (e.g., JWT verification, password hashing) and file storage
  behind interfaces so swapping implementations requires only configuration/adapter changes.
- **Stateless Backend:** Keep Quarkus endpoints stateless (no local disk session state) so the container deploys cleanly
  to Google Cloud Run.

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

- In the `docs/` folder (subfolders `backend/`, `frontend/`, `database/`, `infrastructure/`), keep documentation of the
  major updates you did. Only write the documentation after you wrote the actual code and all tests were passed
  successfully. Keep the documentation precise but make sure it is understandable afterwards, what was done.

Safety:

- Make the application safe right from the start. This application may be used as a freely available app soon, therefore
  the user data has to be safe as well as the login procedure.

## Workflow

- For non-trivial changes touching schemas or risk methodology, outline the plan and affected files before editing.
- Keep diffs focused on the requested feature; do not refactor unrelated modules in the same change.
- Use short-lived feature branches for development of new features with a understandable naming convention.
