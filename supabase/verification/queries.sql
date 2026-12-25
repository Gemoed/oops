-- Documented maintainer queries for Oops anonymous telemetry.
-- Run with service-level credentials (dashboard SQL editor / Supabase MCP); the shipped
-- publishable/anon key has no access to the private telemetry schema.

-- 1. Event volume per UTC day.
select
  date_trunc('day', received_at) as day,
  event_name,
  count(*) as records
from telemetry.log_records
group by 1, 2
order by 1 desc, 2;

-- 2. Daily aggregated usage counters (delta sums; never raw per-interaction rows).
select
  attributes ->> 'day' as local_day,
  attributes ->> 'action' as action,
  coalesce(attributes ->> 'detail', '') as detail,
  sum((attributes ->> 'count')::bigint) as total_count
from telemetry.log_records
where event_name = 'usage_counts'
group by 1, 2, 3
order by 1 desc, 2, 3;

-- 3. Daily launches with previous-session outcome.
select
  date_trunc('day', received_at) as day,
  attributes ->> 'previous_session' as previous_session,
  count(*) as launches
from telemetry.log_records
where event_name = 'app_launched'
group by 1, 2
order by 1 desc, 2;

-- 4. Crash and background-eviction reports per day.
select
  date_trunc('day', received_at) as day,
  event_name,
  count(*) as events,
  avg((attributes ->> 'session_duration_ms')::bigint) as avg_session_ms
from telemetry.log_records
where event_name in ('app_crashed', 'app_background_evicted')
group by 1, 2
order by 1 desc, 2;

-- 5. Launch performance (first frame) percentiles per app version.
select
  app_version,
  count(*) as samples,
  percentile_cont(0.5) within group (order by (attributes ->> 'duration_ms')::bigint) as p50_ms,
  percentile_cont(0.95) within group (order by (attributes ->> 'duration_ms')::bigint) as p95_ms
from telemetry.log_records
where event_name = 'perf_launch'
group by app_version
order by app_version;

-- 6. Privacy audit: inspect distinct compact attribute values for unexpected content.
--    All values here must be enums, dates, or numeric counters from the event catalog.
select
  event_name,
  attributes
from telemetry.log_records
order by received_at desc
limit 50;

-- 7. Retention/health checks.
select
  min(received_at) as oldest_record,
  max(received_at) as newest_record,
  count(*) as total_records
from telemetry.log_records;

select count(*) as active_rate_buckets
from telemetry.install_rate_buckets
where bucket_start >= now() - interval '2 days';
