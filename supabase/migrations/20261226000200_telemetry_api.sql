-- Oops anonymous telemetry — lockdown and validated insert-only ingestion RPC.
-- Feature: specs/045-anonymous-telemetry-self-update
-- Contract: specs/045-anonymous-telemetry-self-update/contracts/supabase-backend-contract.md

-- ---------------------------------------------------------------------------
-- Lockdown: RLS enabled + forced with zero client policies; all privileges on
-- the private schema revoked from API roles. Only public.ingest_otlp is callable.
-- ---------------------------------------------------------------------------
alter table telemetry.event_catalog enable row level security;
alter table telemetry.log_records enable row level security;
alter table telemetry.install_rate_buckets enable row level security;
alter table telemetry.event_catalog force row level security;
alter table telemetry.log_records force row level security;
alter table telemetry.install_rate_buckets force row level security;
-- Intentionally NO policies are created: all direct client access is denied.

revoke all on schema telemetry from public, anon, authenticated;
revoke all on all tables in schema telemetry from public, anon, authenticated;
revoke all on all sequences in schema telemetry from public, anon, authenticated;
revoke all on all functions in schema telemetry from public, anon, authenticated;
revoke execute on function telemetry.purge_expired() from public, anon, authenticated;

-- Defense in depth: no stale grants on the API-exposed public schema.
revoke all on all tables in schema public from anon, authenticated;
revoke all on all sequences in schema public from anon, authenticated;

-- ---------------------------------------------------------------------------
-- Private validation helpers (never executable by API roles).
-- ---------------------------------------------------------------------------
create or replace function telemetry.is_uuid(value text)
returns boolean
language sql
immutable
set search_path = ''
as $$
  select value is not null
    and value ~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$';
$$;

create or replace function telemetry.usage_action_allowed(action text)
returns boolean
language sql
immutable
set search_path = ''
as $$
  select action in (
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
  );
$$;

create or replace function telemetry.usage_action_requires_detail(action text)
returns boolean
language sql
immutable
set search_path = ''
as $$
  select action in ('settings_pane_opened', 'protection_setting_changed');
$$;

create or replace function telemetry.valid_usage_detail(action text, detail text)
returns boolean
language sql
immutable
set search_path = ''
as $$
  select case
    when action = 'settings_pane_opened' then detail in (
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
    when action = 'protection_setting_changed' then detail in (
      'tracking_protection',
      'https_only',
      'doh',
      'gpc',
      'block_private_screenshots',
      'cookie_banners',
      'ad_block'
    )
    else false
  end;
$$;

-- Parses an OTLP attribute array into a flat jsonb map of scalars, rejecting
-- unknown value kinds, duplicate keys, non-scalar values and oversized strings.
create or replace function telemetry.otlp_parse_attributes(
  attrs jsonb,
  max_str_len integer default 64
)
returns jsonb
language plpgsql
immutable
set search_path = ''
as $$
declare
  v_result jsonb := '{}'::jsonb;
  v_item jsonb;
  v_key text;
  v_value jsonb;
  v_kind_count integer;
  v_parsed jsonb;
  v_str text;
begin
  if attrs is null or jsonb_typeof(attrs) <> 'array' then
    raise exception 'invalid_attributes' using errcode = '22023';
  end if;

  for v_item in select e.value from jsonb_array_elements(attrs) as e(value) loop
    if jsonb_typeof(v_item) <> 'object' then
      raise exception 'invalid_attributes' using errcode = '22023';
    end if;

    v_key := v_item ->> 'key';
    if v_key is null or v_key = '' or char_length(v_key) > 64 then
      raise exception 'invalid_attributes' using errcode = '22023';
    end if;
    if v_result ? v_key then
      raise exception 'duplicate_attribute' using errcode = '22023';
    end if;

    v_value := v_item -> 'value';
    if v_value is null or jsonb_typeof(v_value) <> 'object' then
      raise exception 'invalid_attributes' using errcode = '22023';
    end if;

    v_kind_count :=
      (case when v_value ? 'stringValue' then 1 else 0 end) +
      (case when v_value ? 'intValue' then 1 else 0 end) +
      (case when v_value ? 'boolValue' then 1 else 0 end);
    if v_kind_count <> 1
       or (v_value - 'stringValue' - 'intValue' - 'boolValue') <> '{}'::jsonb then
      raise exception 'invalid_attributes' using errcode = '22023';
    end if;

    if v_value ? 'stringValue' then
      if jsonb_typeof(v_value -> 'stringValue') <> 'string' then
        raise exception 'invalid_attributes' using errcode = '22023';
      end if;
      v_str := v_value ->> 'stringValue';
      if char_length(v_str) > max_str_len then
        raise exception 'invalid_attributes' using errcode = '22023';
      end if;
      v_parsed := to_jsonb(v_str);
    elsif v_value ? 'intValue' then
      if jsonb_typeof(v_value -> 'intValue') not in ('string', 'number') then
        raise exception 'invalid_attributes' using errcode = '22023';
      end if;
      v_str := v_value ->> 'intValue';
      if v_str !~ '^-?[0-9]{1,18}$' then
        raise exception 'invalid_attributes' using errcode = '22023';
      end if;
      v_parsed := to_jsonb(v_str::bigint);
    else
      if jsonb_typeof(v_value -> 'boolValue') <> 'boolean' then
        raise exception 'invalid_attributes' using errcode = '22023';
      end if;
      v_parsed := v_value -> 'boolValue';
    end if;

    v_result := v_result || jsonb_build_object(v_key, v_parsed);
  end loop;

  return v_result;
end;
$$;

revoke all on function telemetry.is_uuid(text) from public, anon, authenticated;
revoke all on function telemetry.usage_action_allowed(text) from public, anon, authenticated;
revoke all on function telemetry.usage_action_requires_detail(text) from public, anon, authenticated;
revoke all on function telemetry.valid_usage_detail(text, text) from public, anon, authenticated;
revoke all on function telemetry.otlp_parse_attributes(jsonb, integer) from public, anon, authenticated;

-- ---------------------------------------------------------------------------
-- Public ingestion RPC: validates an OTLP/JSON log document and inserts rows
-- atomically into the private telemetry schema.
-- ---------------------------------------------------------------------------
create or replace function public.ingest_otlp(payload jsonb)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_resource_logs jsonb;
  v_resource_log jsonb;
  v_resource jsonb;
  v_attrs jsonb;
  v_first_resource_attrs jsonb;
  v_scope_logs jsonb;
  v_scope_log jsonb;
  v_scope jsonb;
  v_log_records jsonb;
  v_record jsonb;
  v_record_attrs jsonb;
  v_attr_key text;
  v_allowed text[];
  v_event_max integer;
  v_max_per_hour integer := 0;
  v_event_name text;
  v_event_id uuid;
  v_install_id uuid;
  v_session_id uuid;
  v_app_version text;
  v_app_build bigint;
  v_os_version text;
  v_environment text;
  v_previous_session text;
  v_enabled boolean;
  v_source text;
  v_duration_ms bigint;
  v_session_duration_ms bigint;
  v_day text;
  v_action text;
  v_detail text;
  v_count bigint;
  v_time_unix_nano text;
  v_nanos numeric;
  v_occurred_at timestamptz;
  v_record_count integer := 0;
  v_bucket_start timestamptz;
  v_new_count integer;
  v_rows jsonb := '[]'::jsonb;
  v_row jsonb;
  v_inserted integer;
  v_accepted integer := 0;
  v_key_count integer;
begin
  if payload is null
     or jsonb_typeof(payload) <> 'object'
     or pg_column_size(payload) > 65536 then
    raise exception 'invalid_payload' using errcode = '22023';
  end if;

  v_resource_logs := payload -> 'resourceLogs';
  if v_resource_logs is null
     or jsonb_typeof(v_resource_logs) <> 'array'
     or jsonb_array_length(v_resource_logs) < 1
     or jsonb_array_length(v_resource_logs) > 5 then
    raise exception 'invalid_payload' using errcode = '22023';
  end if;

  for v_resource_log in
    select e.value from jsonb_array_elements(v_resource_logs) as e(value)
  loop
    if jsonb_typeof(v_resource_log) <> 'object' then
      raise exception 'invalid_payload' using errcode = '22023';
    end if;

    v_resource := v_resource_log -> 'resource';
    if v_resource is null or jsonb_typeof(v_resource) <> 'object' then
      raise exception 'invalid_resource_attributes' using errcode = '22023';
    end if;

    v_attrs := telemetry.otlp_parse_attributes(v_resource -> 'attributes', 64);
    v_key_count := (select count(*) from jsonb_object_keys(v_attrs));
    if v_key_count <> 9
       or not (v_attrs ? 'service.name')
       or not (v_attrs ? 'distinct_id')
       or not (v_attrs ? '$session_id')
       or not (v_attrs ? 'app_version')
       or not (v_attrs ? 'app_build')
       or not (v_attrs ? 'os_version')
       or not (v_attrs ? 'environment')
       or not (v_attrs ? '$process_person_profile')
       or not (v_attrs ? '$geoip_disable') then
      raise exception 'invalid_resource_attributes' using errcode = '22023';
    end if;

    if v_attrs ->> 'service.name' is distinct from 'oops-android'
       or not telemetry.is_uuid(v_attrs ->> 'distinct_id')
       or not telemetry.is_uuid(v_attrs ->> '$session_id')
       or v_attrs ->> 'app_version' is null
       or char_length(trim(v_attrs ->> 'app_version')) = 0
       or char_length(v_attrs ->> 'app_version') > 32
       or v_attrs ->> 'os_version' is null
       or char_length(trim(v_attrs ->> 'os_version')) = 0
       or char_length(v_attrs ->> 'os_version') > 32
       or jsonb_typeof(v_attrs -> 'app_build') <> 'number'
       or v_attrs ->> 'environment' not in ('dev', 'test', 'production')
       or jsonb_typeof(v_attrs -> '$process_person_profile') <> 'boolean'
       or (v_attrs ->> '$process_person_profile')::boolean is distinct from false
       or jsonb_typeof(v_attrs -> '$geoip_disable') <> 'boolean'
       or (v_attrs ->> '$geoip_disable')::boolean is distinct from true then
      raise exception 'invalid_resource_attributes' using errcode = '22023';
    end if;

    if v_first_resource_attrs is null then
      v_first_resource_attrs := v_attrs;
      v_install_id := (v_attrs ->> 'distinct_id')::uuid;
      v_session_id := (v_attrs ->> '$session_id')::uuid;
      v_app_version := v_attrs ->> 'app_version';
      v_app_build := (v_attrs ->> 'app_build')::bigint;
      v_os_version := v_attrs ->> 'os_version';
      v_environment := v_attrs ->> 'environment';
    elsif v_attrs <> v_first_resource_attrs then
      raise exception 'invalid_resource_attributes' using errcode = '22023';
    end if;

    v_scope_logs := v_resource_log -> 'scopeLogs';
    if v_scope_logs is null
       or jsonb_typeof(v_scope_logs) <> 'array'
       or jsonb_array_length(v_scope_logs) < 1 then
      raise exception 'invalid_payload' using errcode = '22023';
    end if;

    for v_scope_log in
      select e.value from jsonb_array_elements(v_scope_logs) as e(value)
    loop
      if jsonb_typeof(v_scope_log) <> 'object' then
        raise exception 'invalid_payload' using errcode = '22023';
      end if;

      v_scope := v_scope_log -> 'scope';
      if v_scope is null
         or jsonb_typeof(v_scope) <> 'object'
         or (v_scope ->> 'name') is distinct from 'oops.android.telemetry' then
        raise exception 'invalid_scope' using errcode = '22023';
      end if;

      v_log_records := v_scope_log -> 'logRecords';
      if v_log_records is null or jsonb_typeof(v_log_records) <> 'array' then
        raise exception 'invalid_payload' using errcode = '22023';
      end if;

      for v_record in
        select e.value from jsonb_array_elements(v_log_records) as e(value)
      loop
        if jsonb_typeof(v_record) <> 'object' then
          raise exception 'invalid_record' using errcode = '22023';
        end if;

        v_record_count := v_record_count + 1;
        if v_record_count > 60 then
          raise exception 'too_many_records' using errcode = '22023';
        end if;

        v_event_name := v_record -> 'body' ->> 'stringValue';
        if v_event_name is null
           or not exists (
             select 1 from telemetry.event_catalog c where c.event_name = v_event_name
           ) then
          raise exception 'unknown_event' using errcode = '22023';
        end if;

        select c.allowed_attributes, c.max_records_per_hour
          into v_allowed, v_event_max
          from telemetry.event_catalog c
         where c.event_name = v_event_name;
        v_max_per_hour := greatest(v_max_per_hour, v_event_max);

        v_record_attrs := telemetry.otlp_parse_attributes(v_record -> 'attributes', 64);
        if not (v_record_attrs ? 'event_id')
           or jsonb_typeof(v_record_attrs -> 'event_id') <> 'string'
           or not telemetry.is_uuid(v_record_attrs ->> 'event_id') then
          raise exception 'invalid_event_id' using errcode = '22023';
        end if;
        v_event_id := (v_record_attrs ->> 'event_id')::uuid;

        for v_attr_key in
          select k from jsonb_object_keys(v_record_attrs) as k
        loop
          if v_attr_key <> 'event_id' and not (v_attr_key = any(v_allowed)) then
            raise exception 'unknown_attribute' using errcode = '22023';
          end if;
        end loop;

        if v_record -> 'timeUnixNano' is null then
          raise exception 'invalid_timestamp' using errcode = '22023';
        end if;
        if jsonb_typeof(v_record -> 'timeUnixNano') in ('string', 'number') then
          v_time_unix_nano := v_record ->> 'timeUnixNano';
        else
          raise exception 'invalid_timestamp' using errcode = '22023';
        end if;
        if v_time_unix_nano !~ '^[0-9]{1,30}$' then
          raise exception 'invalid_timestamp' using errcode = '22023';
        end if;
        v_nanos := v_time_unix_nano::numeric;
        v_occurred_at := to_timestamp(floor(v_nanos / 1000000000)::double precision);
        if v_occurred_at < now() - interval '7 days'
           or v_occurred_at > now() + interval '5 minutes' then
          raise exception 'invalid_timestamp' using errcode = '22023';
        end if;

        if v_event_name = 'usage_counts' then
          if not (v_record_attrs ? 'day')
             or not (v_record_attrs ? 'action')
             or not (v_record_attrs ? 'count') then
            raise exception 'invalid_usage_counts' using errcode = '22023';
          end if;
          if jsonb_typeof(v_record_attrs -> 'day') <> 'string'
             or jsonb_typeof(v_record_attrs -> 'action') <> 'string'
             or jsonb_typeof(v_record_attrs -> 'count') <> 'number' then
            raise exception 'invalid_usage_counts' using errcode = '22023';
          end if;
          v_day := v_record_attrs ->> 'day';
          if v_day !~ '^[0-9]{4}-[0-9]{2}-[0-9]{2}$' then
            raise exception 'invalid_usage_counts' using errcode = '22023';
          end if;
          begin
            perform v_day::date;
          exception when others then
            raise exception 'invalid_usage_counts' using errcode = '22023';
          end;
          v_action := v_record_attrs ->> 'action';
          if not telemetry.usage_action_allowed(v_action) then
            raise exception 'invalid_usage_counts' using errcode = '22023';
          end if;
          if telemetry.usage_action_requires_detail(v_action) then
            if not (v_record_attrs ? 'detail')
               or jsonb_typeof(v_record_attrs -> 'detail') <> 'string' then
              raise exception 'invalid_usage_counts' using errcode = '22023';
            end if;
            v_detail := v_record_attrs ->> 'detail';
            if not telemetry.valid_usage_detail(v_action, v_detail) then
              raise exception 'invalid_usage_counts' using errcode = '22023';
            end if;
          elsif v_record_attrs ? 'detail' then
            raise exception 'invalid_usage_counts' using errcode = '22023';
          end if;
          v_count := (v_record_attrs ->> 'count')::bigint;
          if v_count < 1 or v_count > 100000 then
            raise exception 'invalid_usage_counts' using errcode = '22023';
          end if;

        elsif v_event_name = 'telemetry_preference_toggled' then
          if (select count(*) from jsonb_object_keys(v_record_attrs)) <> 3
             or not (v_record_attrs ? 'enabled')
             or not (v_record_attrs ? 'source')
             or jsonb_typeof(v_record_attrs -> 'enabled') <> 'boolean'
             or jsonb_typeof(v_record_attrs -> 'source') <> 'string' then
            raise exception 'invalid_record' using errcode = '22023';
          end if;
          v_enabled := (v_record_attrs ->> 'enabled')::boolean;
          v_source := v_record_attrs ->> 'source';
          if v_source not in ('settings', 'onboarding') then
            raise exception 'invalid_record' using errcode = '22023';
          end if;

        elsif v_event_name = 'app_launched' then
          if (select count(*) from jsonb_object_keys(v_record_attrs)) <> 2
             or not (v_record_attrs ? 'previous_session')
             or jsonb_typeof(v_record_attrs -> 'previous_session') <> 'string' then
            raise exception 'invalid_record' using errcode = '22023';
          end if;
          v_previous_session := v_record_attrs ->> 'previous_session';
          if v_previous_session not in ('clean', 'unclean') then
            raise exception 'invalid_record' using errcode = '22023';
          end if;

        elsif v_event_name = 'perf_launch' then
          if (select count(*) from jsonb_object_keys(v_record_attrs)) <> 2
             or not (v_record_attrs ? 'duration_ms')
             or jsonb_typeof(v_record_attrs -> 'duration_ms') <> 'number' then
            raise exception 'invalid_record' using errcode = '22023';
          end if;
          v_duration_ms := (v_record_attrs ->> 'duration_ms')::bigint;
          if v_duration_ms < 0 or v_duration_ms > 600000 then
            raise exception 'invalid_record' using errcode = '22023';
          end if;

        elsif v_event_name in ('app_crashed', 'app_background_evicted') then
          if (select count(*) from jsonb_object_keys(v_record_attrs)) <> 2
             or not (v_record_attrs ? 'session_duration_ms')
             or jsonb_typeof(v_record_attrs -> 'session_duration_ms') <> 'number' then
            raise exception 'invalid_record' using errcode = '22023';
          end if;
          v_session_duration_ms := (v_record_attrs ->> 'session_duration_ms')::bigint;
          if v_session_duration_ms < 0 then
            raise exception 'invalid_record' using errcode = '22023';
          end if;
        end if;

        if pg_column_size(v_record_attrs - 'event_id') > 2048 then
          raise exception 'invalid_attributes' using errcode = '22023';
        end if;

        v_rows := v_rows || jsonb_build_array(
          jsonb_build_object(
            'event_id', v_event_id,
            'event_name', v_event_name,
            'occurred_at_epoch', extract(epoch from v_occurred_at),
            'attributes', v_record_attrs - 'event_id'
          )
        );
      end loop;
    end loop;
  end loop;

  if v_record_count < 1 or v_record_count > 60 then
    raise exception 'invalid_record_count' using errcode = '22023';
  end if;

  v_bucket_start := date_trunc('hour', now());
  insert into telemetry.install_rate_buckets (install_id, bucket_start, record_count)
  values (v_install_id, v_bucket_start, v_record_count)
  on conflict (install_id, bucket_start)
  do update set record_count = telemetry.install_rate_buckets.record_count + excluded.record_count
  returning record_count into v_new_count;

  if v_new_count > v_max_per_hour then
    raise exception 'rate_limited' using errcode = 'P0001';
  end if;

  for v_row in
    select e.value from jsonb_array_elements(v_rows) as e(value)
  loop
    insert into telemetry.log_records (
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
    )
    values (
      (v_row ->> 'event_id')::uuid,
      v_install_id,
      v_session_id,
      v_row ->> 'event_name',
      v_environment,
      to_timestamp((v_row ->> 'occurred_at_epoch')::double precision),
      v_app_version,
      v_app_build,
      v_os_version,
      v_row -> 'attributes'
    )
    on conflict (event_id) do nothing;
    get diagnostics v_inserted = row_count;
    v_accepted := v_accepted + v_inserted;
  end loop;

  return jsonb_build_object(
    'accepted', v_accepted,
    'duplicates', v_record_count - v_accepted
  );
end;
$$;

revoke all on function public.ingest_otlp(jsonb) from public, authenticated;
grant execute on function public.ingest_otlp(jsonb) to anon;
