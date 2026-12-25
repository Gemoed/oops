-- Oops anonymous telemetry — private schema, tables, catalog seed and retention.
-- Feature: specs/045-anonymous-telemetry-self-update
-- Contract: specs/045-anonymous-telemetry-self-update/contracts/supabase-backend-contract.md

create schema if not exists telemetry;

create table if not exists telemetry.event_catalog (
  event_name text primary key,
  allowed_attributes text[] not null,
  max_records_per_hour integer not null default 240
);

insert into telemetry.event_catalog (event_name, allowed_attributes, max_records_per_hour)
values
  ('app_launched', array['previous_session'], 240),
  ('perf_launch', array['duration_ms'], 240),
  ('app_crashed', array['session_duration_ms'], 240),
  ('app_background_evicted', array['session_duration_ms'], 240),
  ('telemetry_preference_toggled', array['enabled', 'source'], 240),
  ('usage_counts', array['day', 'action', 'detail', 'count'], 240)
on conflict (event_name) do update
  set allowed_attributes = excluded.allowed_attributes,
      max_records_per_hour = excluded.max_records_per_hour;

create table if not exists telemetry.log_records (
  id bigint generated always as identity primary key,
  event_id uuid not null unique,
  install_id uuid not null,
  session_id uuid not null,
  event_name text not null references telemetry.event_catalog(event_name),
  environment text not null check (environment in ('dev', 'test', 'production')),
  occurred_at timestamptz not null,
  received_at timestamptz not null default now(),
  app_version text not null check (char_length(app_version) <= 32),
  app_build bigint not null,
  os_version text not null check (char_length(os_version) <= 32),
  attributes jsonb not null default '{}'::jsonb
    check (pg_column_size(attributes) <= 2048),
  check (
    received_at - interval '7 days' <= occurred_at
    and occurred_at <= now() + interval '5 minutes'
  )
);

create index if not exists log_records_install_received_idx
  on telemetry.log_records (install_id, received_at);
create index if not exists log_records_event_occurred_idx
  on telemetry.log_records (event_name, occurred_at);
create index if not exists log_records_occurred_idx
  on telemetry.log_records (occurred_at);

create table if not exists telemetry.install_rate_buckets (
  install_id uuid not null,
  bucket_start timestamptz not null,
  record_count integer not null default 0,
  primary key (install_id, bucket_start)
);

create or replace function telemetry.purge_expired()
returns void
language sql
security definer
set search_path = ''
as $$
  delete from telemetry.log_records
   where received_at < now() - interval '180 days';
  delete from telemetry.install_rate_buckets
   where bucket_start < now() - interval '2 days';
$$;

-- Retention scheduling: attempt pg_cron when available; otherwise the operator schedule
-- documented in supabase/README.md applies.
do $$
begin
  if exists (select 1 from pg_available_extensions where name = 'pg_cron') then
    begin
      create extension if not exists pg_cron;
    exception when others then
      raise notice 'pg_cron extension unavailable: %', sqlerrm;
    end;
  end if;

  if exists (select 1 from pg_extension where extname = 'pg_cron') then
    begin
      perform cron.schedule(
        'telemetry-purge',
        '0 3 * * *',
        'select telemetry.purge_expired();'
      );
    exception when others then
      raise notice 'pg_cron schedule failed: %', sqlerrm;
    end;
  end if;
end
$$;
