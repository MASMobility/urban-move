SELECT
  reservation_id,
  min_by(user_id, occurred_at) FILTER (WHERE event_type = 'VehicleReserved') AS user_id,
  min_by(vehicle_id, occurred_at) FILTER (WHERE event_type = 'VehicleReserved') AS vehicle_id,
  min_by(zone_id, occurred_at) FILTER (WHERE event_type = 'VehicleReserved') AS zone_id,
  min(occurred_at) FILTER (WHERE event_type = 'VehicleReserved') AS reserved_at,
  max_by(json_extract_scalar(data, '$.expiresAt'), occurred_at) FILTER (WHERE event_type IN ('VehicleReserved', 'ReservationConfirmed')) AS expires_at,
  min(occurred_at) FILTER (WHERE event_type = 'ReservationConfirmed') AS confirmed_at,
  min(occurred_at) FILTER (WHERE event_type = 'RideStarted') AS ride_started_at,
  min(occurred_at) FILTER (WHERE event_type = 'ReservationCancelled') AS cancelled_at,
  min(occurred_at) FILTER (WHERE event_type = 'ReservationExpired') AS expired_at,
  min_by(reason, occurred_at) FILTER (WHERE event_type = 'ReservationCancelled') AS cancel_reason
FROM "{{database}}"."curated_events"
WHERE day IN ({{days}})
  AND event_type IN ('VehicleReserved', 'ReservationConfirmed', 'ReservationCancelled', 'ReservationExpired', 'RideStarted')
GROUP BY reservation_id
HAVING count_if(event_type = 'VehicleReserved') > 0
