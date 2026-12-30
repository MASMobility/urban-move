  SELECT
    order_id,
    from_zone_id,
    to_zone_id,
    source,
    hotspot_event_id,
    vehicle_ids,
    json_array_length(vehicle_ids) AS vehicle_count,
    CASE WHEN completed_at IS NOT NULL THEN 'completed' ELSE coalesce(last_status, 'pending') END AS status,
    assigned_crew,
    created_at,
    assigned_at,
    started_at,
    coalesce(completed_at, cancelled_at) AS closed_at,
    date_diff('minute', created_at, started_at) AS minutes_until_started,
    date_diff('minute', started_at, completed_at) AS minutes_moving
  FROM (
    SELECT
      order_id,
      max(from_zone_id) AS from_zone_id,
      max(to_zone_id) AS to_zone_id,
      max(json_extract_scalar(data, '$.source')) AS source,
      max(json_extract_scalar(data, '$.hotspotEventId')) AS hotspot_event_id,
      max_by(json_format(json_extract(data, '$.vehicleIds')), occurred_at) AS vehicle_ids,
      max_by(status, occurred_at) FILTER (WHERE event_type = 'RelocationOrderUpdated') AS last_status,
      max_by(json_extract_scalar(data, '$.assignedCrew'), occurred_at) FILTER (WHERE json_extract_scalar(data, '$.assignedCrew') IS NOT NULL) AS assigned_crew,
      min(occurred_at) FILTER (WHERE event_type = 'RelocationOrderCreated') AS created_at,
      min(occurred_at) FILTER (WHERE event_type = 'RelocationOrderUpdated' AND status = 'assigned') AS assigned_at,
      min(occurred_at) FILTER (WHERE event_type = 'RelocationOrderUpdated' AND status = 'in_progress') AS started_at,
      min(occurred_at) FILTER (WHERE event_type = 'RelocationOrderUpdated' AND status = 'cancelled') AS cancelled_at,
      min(occurred_at) FILTER (WHERE event_type = 'RelocationOrderCompleted') AS completed_at
    FROM "{{database}}"."curated_events"
    WHERE event_type IN ('RelocationOrderCreated', 'RelocationOrderUpdated', 'RelocationOrderCompleted')
    GROUP BY order_id
  )
