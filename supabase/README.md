# Oops Telemetry Backend (Supabase)

Anonymous telemetry for Oops uses two Supabase Free-tier projects: one production project
(`oops-telemetry-prod`) and one shared non-production project (`oops-telemetry-nonprod`).
Each project exposes one insert-only table, `public.telemetry_events`, through PostgREST
(`POST /rest/v1/telemetry_events`). The shipped publishable/anon key can only INSERT rows
that pass the table's CHECK constraints.

Contract: `specs/045-anonymous-telemetry-self-update/contracts/supabase-backend-contract.md`.

## Security model

- `public.telemetry_events`: RLS **enabled and forced** with one policy,
  `telemetry_events_anon_insert`, allowing `INSERT` for `anon` only.
- `anon` has column-level `INSERT` on exactly the ten client-supplied columns
  (`event_id`, `install_id`, `session_id`, `event_name`, `environment`, `occurred_at`,
  `app_version`, `app_build`, `os_version`, `attributes`). `received_at` is server-defaulted
  and not insertable by `anon`.
- No `SELECT`, `UPDATE`, or `DELETE` grant or policy exists for `anon`/`authenticated`;
  the publishable key cannot read or modify stored rows.
- CHECK constraints enforce all ingestion limits directly on the table:
  - `event_name` in `app_launched`, `perf_launch`, `app_crashed`, `app_background_evicted`,
    `telemetry_preference_toggled`, `usage_counts`
  - `environment` in `dev`, `test`, `production`
  - `app_version` and `os_version` are trimmed strings of 1–32 chars; `app_build >= 0`
  - `attributes` is a JSON object with `pg_column_size(attributes) <= 2048` and
    `octet_length(attributes::text) <= 2048`
  - `occurred_at` is within `[received_at - 7 days, now() + 5 minutes]`
  - exact per-event attribute shapes/types/ranges and usage action/detail allow-lists
    (same catalog as the old RPC, including 1–100000 count and valid calendar day)
- Primary key on `event_id` makes rows unique; the client sends plain inserts and treats
  HTTP 409 (`23505`) duplicates as already delivered (resolving mixed batches row-by-row).
- The old `public.ingest_otlp` RPC, private `telemetry.event_catalog`,
  `telemetry.log_records`, `telemetry.install_rate_buckets`, and helper functions were
  dropped. The private `telemetry` schema now contains only `telemetry.purge_expired()`
  (`SECURITY DEFINER`, `search_path = ''`, no API-role execute or schema usage).
- Direct insert + CHECK constraints only: there is no Edge Function, server-side rate
  limit, or additional gateway by design. Abuse is bounded by the CHECK constraints and the
  Free plan's $0/no-payment spend ceiling.
- `telemetry.purge_expired()` deletes rows with `received_at < now() - interval '180 days'`.
  Scheduled daily at 03:00 UTC via `pg_cron` (`telemetry-purge`) on both projects.
- Service-role keys, database passwords, and personal access tokens are never embedded in
  the app, BuildConfig, repository, or logs.

## Migrations

Applied in filename order to both projects via Supabase MCP `apply_migration`:

1. `supabase/migrations/20261226000100_telemetry_schema.sql` (migration name `telemetry_schema`)
2. `supabase/migrations/20261226000200_telemetry_api.sql` (migration name `telemetry_api`)
3. `supabase/migrations/20261226000300_telemetry_direct_insert.sql` (migration name `telemetry_direct_insert`)

Migration 3 copies existing rows into `public.telemetry_events`, applies RLS/grants/CHECK
constraints, repoints `telemetry.purge_expired()` to the new table, and removes the old
RPC-backed objects. It is safe for a fresh project too (the copy selects zero rows).

## Provisioning runbook (re-provision or rotate)

1. Verify the Supabase MCP is connected and the organization is on the Free plan
   (`get_organization`). Two active Free-tier projects are allowed.
2. Create `oops-telemetry-prod` and `oops-telemetry-nonprod` on the Free plan
   (region `ap-south-1` for this Oops deployment).
3. Apply every migration in `supabase/migrations/` in filename order to both projects.
4. Confirm the direct-insert lockdown via catalog SQL:
   - only `public.telemetry_events` in `public`/`telemetry` tables, `relrowsecurity=true` and
     `relforcerowsecurity=true`
   - one policy (`telemetry_events_anon_insert`, command `INSERT`, role `anon`, `with_check=true`)
   - `anon` has no table-level privileges; exactly ten column-level `INSERT` privileges on
     `public.telemetry_events`; no `SELECT`/`UPDATE`/`DELETE`
   - no routines in `public`; only `telemetry.purge_expired()` in `telemetry` with
     `prosecdef=true`, `search_path=""`, and no `anon`/`authenticated` execute grant
   - `anon` has no `USAGE` on schema `telemetry`
5. Run security advisors (`get_advisors security`); record any findings.
6. Confirm Free plan (`get_organization` → `plan = free`). On the Free plan there is no
   payment method / spend above $0; add a spend cap of $0 if the organization later upgrades.
7. Run the verification script against both projects using only the publishable/anon key:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File supabase/verification/verify_backend.ps1 `
  -ProjectUrl "https://<project-ref>.supabase.co" `
  -PublishableKey "<publishable/anon key>" `
  -Environment "test"   # production project uses -Environment "production"
```

8. Run the service-level V12–V14 checks through Supabase MCP:
   - V12: catalog SQL as in step 4
   - V13: insert a row with `received_at = now() - interval '200 days'` (and a valid
     `occurred_at` within the CHECK window), run `select telemetry.purge_expired();`, confirm
     the old row is gone and fresh rows remain
   - V14: `get_advisors security`

## Client configuration (never committed)

Set these in `local.properties`, `~/.gradle/gradle.properties`, `-P...`, or environment
variables only:

| Gradle property | Env var | Notes |
|---|---|---|
| `oops.telemetryUrl` | `OOPS_TELEMETRY_URL` | Project base https URL (no trailing slash) |
| `oops.telemetryKey` | `OOPS_TELEMETRY_KEY` | Publishable/anon key only; service-role/secret keys are rejected by the build |
| `oops.telemetryEnvironment` | `OOPS_TELEMETRY_ENVIRONMENT` | `dev` / `test` / `production`; defaults to `production` for release |
| `oops.selfUpdateEnabled` | `OOPS_SELF_UPDATE_ENABLED` | Defaults to `true` for release |
| `oops.updateRepository` | `OOPS_UPDATE_REPOSITORY` | Defaults to `Gemoed/oops` |
| `oops.updateTagPrefix` | `OOPS_UPDATE_TAG_PREFIX` | Defaults to `android-v` |
| `oops.updateAssetPrefix` | `OOPS_UPDATE_ASSET_PREFIX` | Defaults to `Oops` |

Debug and benchmark builds always inject `TELEMETRY_ENABLED=false` and
`SELF_UPDATE_ENABLED=false` with empty endpoint/key. Release builds fail configuration when
required telemetry config is missing or malformed. The non-production project's publishable
key is only for local QA/test builds; production release builds use the production project's
publishable key. Rotating a key requires no schema changes: issue a new publishable key,
update local/CI config, and disable the old key in the dashboard.

## Retention fallback

`pg_cron` is available on both provisioned projects and `telemetry-purge` is active
(`0 3 * * *` UTC). If a future project cannot enable `pg_cron`, schedule
`select telemetry.purge_expired();` daily from a maintainer run or Supabase scheduled job and
record the fallback here.

## Provisioning evidence

Recorded: 2026-12-26 (UTC). Non-secret evidence only.

| Item | Production | Non-production (shared dev/test) |
|---|---|---|
| Project name | `oops-telemetry-prod` | `oops-telemetry-nonprod` |
| Project ref | `rtzhuwxoqwbxvdxitcrr` | `coqbyhqltczwwyohawst` |
| Region | `ap-south-1` | `ap-south-1` |
| Plan | Free (`tier_free`) | Free (`tier_free`) |
| Migrations | `telemetry_schema`, `telemetry_api`, `telemetry_direct_insert` | `telemetry_schema`, `telemetry_api`, `telemetry_direct_insert` |
| Publishable key fingerprint | last 4: `0Ml` | last 4: `P21` |
| V1–V11 REST checks (publishable key) | PASS (V1 direct insert 201; V2 replay 409/23505; V3–V7 denied; V4/V8/V9/V10/V11 CHECK rejected 400) | PASS (same) |
| V12 catalog/grants | PASS — 1 table `public.telemetry_events` RLS enabled+forced; 1 `anon` INSERT policy; `anon` column INSERT on 10 columns only, no table-level privileges, no SELECT/UPDATE/DELETE; no `public` routines; only `telemetry.purge_expired()` (SECURITY DEFINER, `search_path=""`, `postgres`-only ACL, no anon schema usage) | PASS (same) |
| V13 retention purge | PASS — seeded 200-day-old row removed, fresh rows retained | PASS (same) |
| `pg_cron` schedule `telemetry-purge` (`0 3 * * *`, active) | PASS | PASS |
| V14 security advisors | PASS — zero lints (`get_advisors security`) | PASS (same) |
| Free-plan / spend protection | Free plan; no payment method; $0 ceiling | Same |

## Maintainer queries

See `supabase/verification/queries.sql` for documented aggregation queries (daily usage
counters, launches, crashes/evictions, launch performance, privacy audit, retention health)
against `public.telemetry_events`.
