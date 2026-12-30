WITH movements AS (
  SELECT
    CASE event_type
      WHEN 'VehicleReserved' THEN zone_id
      WHEN 'AvailabilityAlertCreated' THEN zone_id
      WHEN 'RideStarted' THEN from_zone_id
      ELSE to_zone_id
    END AS zone_id,
    date_format(occurred_at, '%Y-%m-%dT%H') AS hour,
    event_type,
    vehicle_id,
    vehicle_type,
    reservation_id,
    ride_id,
    json_extract_scalar(data, '$.subscriptionId') AS alert_id
  FROM "{{database}}"."curated_events"
  WHERE day IN ({{days}})
    AND event_type IN ('VehicleReserved', 'RideStarted', 'RideFinished', 'AvailabilityAlertCreated')
),
vehicles AS (
  SELECT vehicle_id, min(vehicle_type) AS vehicle_type
  FROM "{{database}}"."curated_events"
  WHERE event_type = 'VehiclePurchased'
  GROUP BY vehicle_id
)
SELECT
  movements.zone_id AS zone_id,
  movements.hour AS hour,
  CASE event_type
    WHEN 'AvailabilityAlertCreated' THEN coalesce(movements.vehicle_type, 'any')
    ELSE coalesce(vehicles.vehicle_type, 'unknown')
  END AS vehicle_type,
  count(DISTINCT CASE WHEN event_type = 'VehicleReserved' THEN reservation_id END) AS reservations,
  count(DISTINCT CASE WHEN event_type = 'RideStarted' THEN ride_id END) AS departures,
  count(DISTINCT CASE WHEN event_type = 'RideFinished' THEN ride_id END) AS arrivals,
  count(DISTINCT alert_id) AS alerts
FROM movements
LEFT JOIN vehicles ON vehicles.vehicle_id = movements.vehicle_id
GROUP BY 1, 2, 3
