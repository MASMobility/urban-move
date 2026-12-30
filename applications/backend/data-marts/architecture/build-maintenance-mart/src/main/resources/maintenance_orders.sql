  SELECT
    order_id,
    vehicle_id,
    task_type,
    reason,
    incident_id,
    zone_id,
    CASE WHEN completed_at IS NOT NULL THEN 'completed' ELSE coalesce(last_status, 'open') END AS status,
    assigned_to,
    opened_at,
    started_at,
    ready_at,
    coalesce(completed_at, cancelled_at) AS closed_at,
    date_diff('minute', opened_at, coalesce(completed_at, cancelled_at)) AS minutes_out_of_service
  FROM (
    SELECT
      order_id,
      min(vehicle_id) AS vehicle_id,
      min_by(task_type, occurred_at) FILTER (WHERE event_type = 'VehicleWithdrawnForMaintenance') AS task_type,
      min_by(reason, occurred_at) FILTER (WHERE event_type = 'VehicleWithdrawnForMaintenance') AS reason,
      max(json_extract_scalar(data, '$.incidentId')) AS incident_id,
      max_by(zone_id, occurred_at) FILTER (WHERE zone_id IS NOT NULL) AS zone_id,
      max_by(status, occurred_at) FILTER (WHERE event_type = 'MaintenanceOrderUpdated') AS last_status,
      max_by(json_extract_scalar(data, '$.assignedTo'), occurred_at) FILTER (WHERE json_extract_scalar(data, '$.assignedTo') IS NOT NULL) AS assigned_to,
      min(occurred_at) FILTER (WHERE event_type = 'VehicleWithdrawnForMaintenance') AS opened_at,
      min(occurred_at) FILTER (WHERE event_type = 'MaintenanceOrderUpdated' AND status = 'in_progress') AS started_at,
      min(occurred_at) FILTER (WHERE event_type = 'MaintenanceOrderUpdated' AND status = 'ready') AS ready_at,
      min(occurred_at) FILTER (WHERE event_type = 'MaintenanceOrderUpdated' AND status = 'cancelled') AS cancelled_at,
      min(occurred_at) FILTER (WHERE event_type = 'VehicleReturnedToService') AS completed_at
    FROM "{{database}}"."curated_events"
    WHERE event_type IN ('VehicleWithdrawnForMaintenance', 'MaintenanceOrderUpdated', 'VehicleReturnedToService')
    GROUP BY order_id
  )
