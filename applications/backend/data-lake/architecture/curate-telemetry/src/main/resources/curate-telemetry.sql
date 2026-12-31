UNLOAD (
  WITH copies AS (
    SELECT
      *,
      row_number() OVER (PARTITION BY event_id ORDER BY occurred_at) AS copy
    FROM "{{database}}"."trusted_events"
    WHERE day = '{{day}}' AND event_type = 'TelemetryReported'
  )
  SELECT
    event_id,
    json_extract_scalar(data, '$.vehicleId') AS vehicle_id,
    CAST(from_iso8601_timestamp(occurred_at) AT TIME ZONE 'UTC' AS timestamp(3)) AS recorded_at,
    CAST(json_extract_scalar(data, '$.location.lat') AS double) AS latitude,
    CAST(json_extract_scalar(data, '$.location.lng') AS double) AS longitude,
    CAST(json_extract_scalar(data, '$.batteryLevel') AS integer) AS battery_level,
    CAST(json_extract_scalar(data, '$.speedKmh') AS double) AS speed_kmh,
    CAST(json_extract_scalar(data, '$.odometerKm') AS double) AS odometer_km,
    CAST(json_extract(data, '$.faultCodes') AS array(varchar)) AS fault_codes
  FROM copies
  WHERE copy = 1
)
TO '{{destination}}'
WITH (format = 'PARQUET', compression = 'SNAPPY')
