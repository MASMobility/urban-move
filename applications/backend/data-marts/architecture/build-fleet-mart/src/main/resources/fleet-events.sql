SELECT
  event_type,
  occurred_at,
  vehicle_id,
  json_format(json_extract(data, '$.vehicleIds')) AS vehicle_ids,
  coalesce(zone_id, to_zone_id, from_zone_id) AS zone_id,
  status,
  reason,
  task_type,
  vehicle_type,
  json_extract_scalar(data, '$.model') AS model,
  json_extract_scalar(data, '$.serialNumber') AS serial_number,
  json_extract_scalar(data, '$.purchaseDate') AS purchased_on
FROM "{{database}}"."curated_events"
WHERE day BETWEEN '{{first_day}}' AND '{{last_day}}'
  AND event_type IN (
    'VehiclePurchased', 'VehicleReserved', 'ReservationCancelled', 'ReservationExpired', 'RideStarted', 'RideFinished',
    'VehicleBatteryLow', 'VehicleWithdrawnForMaintenance', 'MaintenanceOrderUpdated', 'VehicleReturnedToService',
    'RelocationOrderUpdated', 'RelocationOrderCompleted', 'VehicleStatusChanged', 'VehicleRetired'
  )
ORDER BY occurred_at, event_id
