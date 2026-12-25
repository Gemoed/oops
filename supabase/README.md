# Oops Telemetry Backend (Supabase)

Anonymous telemetry for Oops uses two Supabase Free-tier projects: one production project
(`oops-telemetry-prod`) and one shared non-production project (`oops-telemetry-nonprod`).
Each project stores telemetry in a private `telemetry` schema and exposes only one
validated, insert-only RPC: `public.ingest_otlp(payload jsonb)`.

Contract: `specs/045-anonymous-telemetry-self-update/contracts/supabase-backend-contract.md`.

## Security model

- `telemetry.event_catalog`, `telemetry.log_records`, `telemetry.install_rate_buckets`:
  RLS **enabled and forced** with **zero policies**.
- All privileges on schema `telemetry` and its tables/sequences/functions are revoked from
  `public`, `anon`, and `authenticated`.
- The shipped Supabase **publishable/anon key** has only `EXECUTE` on `public.ingest_otlp`.
- `ingest_otlp` is `SECURITY DEFINER` with `search_path = ''` and validates:
  - payload size ≤ 64 KB, resourceLogs 1–5, 1–60 records
  - exact OTLP resource metadata shape and privacy flags (`$process_person_profile=false`,
    `$geoip_disable=true`)
  - catalog event names, attribute keys/types/values, usage action/detail allow-lists
  - timestamps within `[now - 7 days, now + 5 minutes]`
  - per-install rolling hourly cap of 240 records (`install_rate_buckets`)
  - idempotent insert on `event_id` (`ON CONFLICT DO NOTHING`), atomic rollback on error
- `telemetry.purge_expired()` deletes raw records older than 180 days and rate buckets older
  than 2 days. Scheduled daily at 03:00 UTC via `pg_cron` (`telemetry-purge`) on both projects.
- Service-role keys, database passwords, and personal access tokens are never embedded in
  the app, BuildConfig, repository, or logs.

## Migrations

Applied in filename order to both projects via Supabase MCP `apply_migration`:

1. `supabase/migrations/20261226000100_telemetry_schema.sql` (migration name `telemetry_schema`)
2. `supabase/migrations/20261226000200_telemetry_api.sql` (migration name `telemetry_api`)

## Provisioning runbook (re-provision or rotate)

1. Verify the Supabase MCP is connected and the organization is on the Free plan
   (`get_organization`). Two active Free-tier projects are allowed.
2. Create `oops-telemetry-prod` and `oops-telemetry-nonprod` on the Free plan
   (region `ap-south-1` for this Oops deployment).
3. Apply every migration in `supabase/migrations/` in filename order to both projects.
4. Confirm lockdown via catalog SQL:
   - 3 tables in schema `telemetry`, all `relrowsecurity` and `relforcerowsecurity`
   - 0 rows in `pg_policies` for schema `telemetry`
   - `anon` has no schema USAGE, no table privileges, and only `EXECUTE` on
     `public.ingest_otlp(jsonb)`
   - `ingest_otlp` is `prosecdef = true` with `search_path=""`
5. Run security advisors (`get_advisors security`) and record findings. Expected/intentional:
   - `rls_enabled_no_policy` (INFO) — deliberate deny-all client table access
   - `anon_security_definer_function_executable` (WARN) — intentional validated ingestion
     RPC; the only client capability, bounded by schema validation, payload/record caps, and
     per-install hourly rate limit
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
   - V13: insert a row with `received_at = now() - interval '200 days'`, run
     `select telemetry.purge_expired();`, confirm old row removed and fresh rows remain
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
| Migrations | `telemetry_schema`, `telemetry_api` | `telemetry_schema`, `telemetry_api` |
| Publishable key fingerprint | last 4: `0Ml` | last 4: `P21` |
| Verification V1–V11 (REST, publishable key) | PASS | PASS |
| V12 catalog/grants (RLS enabled+forced 3/3, policies 0, API table grants 0, anon EXECUTE ingest_otlp 1, no other grants, SECURITY DEFINER + `search_path=""`) | PASS | PASS |
| V13 retention purge (old row removed, fresh rows retained) | PASS | PASS |
| `pg_cron` schedule `telemetry-purge` (`0 3 * * *`, active) | PASS | PASS |
| V14 security advisors | Only intentional INFO/WARN findings documented above; no unresolved high-risk findings | Same |
| Free-plan / spend protection | Free plan; no payment method; $0 ceiling | Same |

## Maintainer queries

See `supabase/verification/queries.sql` for documented aggregation queries (daily usage
counters, launches, crashes/evictions, launch performance, privacy audit, retention health).
