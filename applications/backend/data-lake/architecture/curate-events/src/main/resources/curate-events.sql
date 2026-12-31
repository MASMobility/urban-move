UNLOAD (
  WITH copies AS (
    SELECT
      *,
      row_number() OVER (PARTITION BY event_id ORDER BY occurred_at) AS copy,
      CASE
        WHEN event_type IN ('UserRegistered', 'ProfileUpdated', 'ProfileDeactivated') THEN 'users'
        WHEN event_type IN ('VehiclePurchased', 'VehicleRetired', 'VehicleStatusChanged', 'VehicleBatteryLow', 'VehicleAnomalyDetected') THEN 'fleet'
        WHEN event_type IN ('VehicleReserved', 'ReservationConfirmed', 'ReservationCancelled', 'ReservationExpired') THEN 'reservations'
        WHEN event_type IN ('RideStarted', 'RideFinished') THEN 'rides'
        WHEN event_type IN ('IncidentReported', 'VehicleWithdrawnForMaintenance', 'MaintenanceOrderUpdated', 'VehicleReturnedToService') THEN 'maintenance'
        WHEN event_type IN ('RelocationOrderCreated', 'RelocationOrderUpdated', 'RelocationOrderCompleted') THEN 'operations'
        WHEN event_type IN ('DemandHotspotDetected', 'AvailabilityAlertCreated', 'AvailabilityAlertClosed') THEN 'demand'
        WHEN event_type IN ('ZoneChanged') THEN 'zones'
      END AS event_domain
    FROM "{{database}}"."trusted_events"
    WHERE day = '{{day}}' AND event_type <> 'TelemetryReported'
  )
  SELECT
    event_id,
    event_type,
    event_domain,
    schema_version,
    CAST(from_iso8601_timestamp(occurred_at) AT TIME ZONE 'UTC' AS timestamp(3)) AS occurred_at,
    producer,
    correlation_id,
    causation_id,
    json_extract_scalar(data, '$.userId') AS user_id,
    json_extract_scalar(data, '$.vehicleId') AS vehicle_id,
    json_extract_scalar(data, '$.reservationId') AS reservation_id,
    json_extract_scalar(data, '$.rideId') AS ride_id,
    json_extract_scalar(data, '$.orderId') AS order_id,
    coalesce(json_extract_scalar(data, '$.zoneId'), json_extract_scalar(data, '$.initialZoneId')) AS zone_id,
    coalesce(json_extract_scalar(data, '$.startZoneId'), json_extract_scalar(data, '$.fromZoneId')) AS from_zone_id,
    coalesce(json_extract_scalar(data, '$.endZoneId'), json_extract_scalar(data, '$.toZoneId')) AS to_zone_id,
    CASE event_type
      WHEN 'VehiclePurchased' THEN json_extract_scalar(data, '$.type')
      ELSE json_extract_scalar(data, '$.vehicleType')
    END AS vehicle_type,
    coalesce(json_extract_scalar(data, '$.status'), json_extract_scalar(data, '$.newStatus')) AS status,
    json_extract_scalar(data, '$.reason') AS reason,
    json_extract_scalar(data, '$.taskType') AS task_type,
    CAST(json_extract_scalar(data, '$.durationMin') AS double) AS duration_min,
    CAST(CAST(json_extract_scalar(data, '$.preliminaryCost.amountCents') AS double) AS bigint) AS cost_cents,
    data,
    event_domain AS domain
  FROM copies
  WHERE copy = 1
)
TO '{{destination}}'
WITH (format = 'PARQUET', compression = 'SNAPPY', partitioned_by = ARRAY['domain'])
