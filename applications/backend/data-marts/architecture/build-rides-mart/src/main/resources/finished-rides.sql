SELECT
  ride_id,
  from_zone_id,
  to_zone_id,
  vehicle_id,
  user_id,
  json_extract_scalar(data, '$.startedAt') AS started_at,
  json_extract_scalar(data, '$.finishedAt') AS finished_at,
  duration_min,
  cost_cents,
  json_extract_scalar(data, '$.distanceKm') AS distance_km
FROM (
  SELECT *, row_number() OVER (PARTITION BY ride_id ORDER BY occurred_at) AS finish
  FROM "{{database}}"."curated_events"
  WHERE day IN ({{days}})
    AND event_type = 'RideFinished'
)
WHERE finish = 1
