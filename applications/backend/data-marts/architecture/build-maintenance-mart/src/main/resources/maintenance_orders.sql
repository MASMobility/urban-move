SELECT
  order_id,
  vehicle_id,
  task_type,
  reason,
  incident_id,
  zone_id,
  status,
  assigned_to,
  opened_at,
  started_at,
  ready_at,
  closed_at,
  minutes_out_of_service
FROM "{{database}}"."maintenance_orders_json"
