SELECT
  order_id,
  from_zone_id,
  to_zone_id,
  source,
  hotspot_event_id,
  vehicle_ids,
  vehicle_count,
  status,
  assigned_crew,
  created_at,
  assigned_at,
  started_at,
  closed_at,
  minutes_until_started,
  minutes_moving
FROM "{{database}}"."relocation_orders_json"
