-- Oops anonymous telemetry — direct PostgREST INSERT with CHECK constraints.
-- Feature: specs/045-anonymous-telemetry-self-update
-- Contract: specs/045-anonymous-telemetry-self-update/contracts/supabase-backend-contract.md
--
-- Replaces the private-schema RPC with a public insert-only table. The publishable/anon key
-- may INSERT validated rows only; SELECT/UPDATE/DELETE remain denied by RLS and grants.

create table if not exists public.telemetry_events (
  event_id uuid primary key,
  install_id uuid not null,
  session_id uuid not null,
  event_name text not null,
  environment text not null,
  occurred_at timestamptz not null,
  received_at timestamptz not null default now(),
  app_version text not null,
  app_build bigint not null,
  os_version text not null,
  attributes jsonb not null default '{}'::jsonb,
  constraint telemetry_events_event_name_check check (
    event_name in (
      'app_launched',
      'perf_launch',
      'app_crashed',
      'app_background_evicted',
      'telemetry_preference_toggled',
      'usage_counts'
    )
  ),
  constraint telemetry_events_environment_check check (
    environment in ('dev', 'test', 'production')
  ),
  constraint telemetry_events_app_version_check check (
    char_length(app_version) between 1 and 32
    and app_version = btrim(app_version)
  ),
  constraint telemetry_events_app_build_check check (
    app_build >= 0
  ),
  constraint telemetry_events_os_version_check check (
    char_length(os_version) between 1 and 32
    and os_version = btrim(os_version)
  ),
  constraint telemetry_events_attributes_size_check check (
    jsonb_typeof(attributes) = 'object'
    and pg_column_size(attributes) <= 2048
    and octet_length(attributes::text) <= 2048
  ),
  constraint telemetry_events_occurred_at_window_check check (
    received_at - interval '7 days' <= occurred_at
    and occurred_at <= now() + interval '5 minutes'
  ),
  constraint telemetry_events_attributes_shape_check check (
    coalesce(
      case event_name
        when 'app_launched' then
          attributes - 'previous_session' = '{}'::jsonb
          and attributes ? 'previous_session'
          and jsonb_typeof(attributes -> 'previous_session') = 'string'
          and attributes ->> 'previous_session' in ('clean', 'unclean')
        when 'perf_launch' then
          attributes - 'duration_ms' = '{}'::jsonb
          and attributes ? 'duration_ms'
          and jsonb_typeof(attributes -> 'duration_ms') = 'number'
          and (attributes ->> 'duration_ms') ~ '^(0|[1-9][0-9]{0,5})$'
          and (attributes ->> 'duration_ms')::integer between 0 and 600000
        when 'app_crashed' then
          attributes - 'session_duration_ms' = '{}'::jsonb
          and attributes ? 'session_duration_ms'
          and jsonb_typeof(attributes -> 'session_duration_ms') = 'number'
          and (attributes ->> 'session_duration_ms') ~ '^(0|[1-9][0-9]{0,15})$'
        when 'app_background_evicted' then
          attributes - 'session_duration_ms' = '{}'::jsonb
          and attributes ? 'session_duration_ms'
          and jsonb_typeof(attributes -> 'session_duration_ms') = 'number'
          and (attributes ->> 'session_duration_ms') ~ '^(0|[1-9][0-9]{0,15})$'
        when 'telemetry_preference_toggled' then
          attributes - 'enabled' - 'source' = '{}'::jsonb
          and attributes ? 'enabled'
          and attributes ? 'source'
          and jsonb_typeof(attributes -> 'enabled') = 'boolean'
          and jsonb_typeof(attributes -> 'source') = 'string'
          and attributes ->> 'source' in ('settings', 'onboarding')
        when 'usage_counts' then
          attributes - 'day' - 'action' - 'detail' - 'count' = '{}'::jsonb
          and attributes ? 'day'
          and attributes ? 'action'
          and attributes ? 'count'
          and jsonb_typeof(attributes -> 'day') = 'string'
          and (attributes ->> 'day') ~ '^[0-9]{4}-[0-9]{2}-[0-9]{2}$'
          and make_date(
            substring(attributes ->> 'day' from 1 for 4)::integer,
            substring(attributes ->> 'day' from 6 for 2)::integer,
            substring(attributes ->> 'day' from 9 for 2)::integer
          ) is not null
          and jsonb_typeof(attributes -> 'action') = 'string'
          and attributes ->> 'action' in (
            'tabs_opened',
            'favicons_skipped',
            'searches',
            'archive_opened',
            'settings_pane_opened',
            'find_in_page_opened',
            'downloads_saved',
            'downloads_failed',
            'downloads_cancelled',
            'clear_browsing_data',
            'pull_to_refresh_timeout',
            'onboarding_completed',
            'protection_setting_changed'
          )
          and jsonb_typeof(attributes -> 'count') = 'number'
          and (attributes ->> 'count') ~ '^(0|[1-9][0-9]{0,5})$'
          and (attributes ->> 'count')::integer between 1 and 100000
          and (
            (
              attributes ->> 'action' in ('settings_pane_opened', 'protection_setting_changed')
              and attributes ? 'detail'
              and jsonb_typeof(attributes -> 'detail') = 'string'
              and case attributes ->> 'action'
                when 'settings_pane_opened' then attributes ->> 'detail' in (
                  'root',
                  'privacy',
                  'tracking_protection',
                  'https_only',
                  'search',
                  'search_engine',
                  'appearance',
                  'tabs_and_links',
                  'data_storage',
                  'clear_browsing_data',
                  'data_collection',
                  'about',
                  'open_source_licenses'
                )
                when 'protection_setting_changed' then attributes ->> 'detail' in (
                  'tracking_protection',
                  'https_only',
                  'doh',
                  'gpc',
                  'block_private_screenshots',
                  'cookie_banners',
                  'ad_block'
                )
                else false
              end
            )
            or (
              attributes ->> 'action' not in ('settings_pane_opened', 'protection_setting_changed')
              and not (attributes ? 'detail')
            )
          )
        else false
      end,
      false
    )
  )
);

-- Preserve any rows already stored by the previous RPC-backed schema.
insert into public.telemetry_events (
  event_id,
  install_id,
  session_id,
  event_name,
  environment,
  occurred_at,
  received_at,
  app_version,
  app_build,
  os_version,
  attributes
)
select
  event_id,
  install_id,
  session_id,
  event_name,
  environment,
  occurred_at,
  received_at,
  app_version,
  app_build,
  os_version,
  attributes
from telemetry.log_records
on conflict (event_id) do nothing;

create index if not exists telemetry_events_install_received_idx
  on public.telemetry_events (install_id, received_at);
create index if not exists telemetry_events_event_occurred_idx
  on public.telemetry_events (event_name, occurred_at);
create index if not exists telemetry_events_occurred_idx
  on public.telemetry_events (occurred_at);

-- RLS: insert-only for anon; no SELECT/UPDATE/DELETE policies exist.
alter table public.telemetry_events enable row level security;
alter table public.telemetry_events force row level security;

revoke all on table public.telemetry_events from public, anon, authenticated;
grant insert (
  event_id,
  install_id,
  session_id,
  event_name,
  environment,
  occurred_at,
  app_version,
  app_build,
  os_version,
  attributes
) on table public.telemetry_events to anon;

drop policy if exists telemetry_events_anon_insert on public.telemetry_events;
create policy telemetry_events_anon_insert
  on public.telemetry_events
  for insert
  to anon
  with check (true);

-- Remove the old RPC and its private-schema objects; keep the retention function and
-- repoint it at the direct-insert table so the existing pg_cron schedule keeps working.
create or replace function telemetry.purge_expired()
returns void
language sql
security definer
set search_path = ''
as $$
  delete from public.telemetry_events
   where received_at < now() - interval '180 days';
$$;

revoke all on function telemetry.purge_expired() from public, anon, authenticated;

drop function if exists public.ingest_otlp(jsonb);
drop function if exists telemetry.otlp_parse_attributes(jsonb, integer);
drop function if exists telemetry.is_uuid(text);
drop function if exists telemetry.usage_action_allowed(text);
drop function if exists telemetry.usage_action_requires_detail(text);
drop function if exists telemetry.valid_usage_detail(text, text);

drop table if exists telemetry.log_records;
drop table if exists telemetry.install_rate_buckets;
drop table if exists telemetry.event_catalog;

revoke all on schema telemetry from public, anon, authenticated;

notify pgrst, 'reload schema';
