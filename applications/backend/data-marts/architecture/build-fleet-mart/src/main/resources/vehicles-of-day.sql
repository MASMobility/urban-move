SELECT
  vehicle_id,
  vehicle_type,
  model,
  serial_number,
  CAST(purchased_on AS text) AS purchased_on,
  zone_id,
  status,
  CAST(status_since AS text) AS status_since,
  low_battery,
  status_after_ride
FROM fleet.vehicle_days
WHERE day = CAST(:day AS date) AND vehicle_id > :after
ORDER BY vehicle_id
LIMIT %d
