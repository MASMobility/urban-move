INSERT INTO fleet.vehicle_changes (vehicle_id, changed_at, zone_id, status)
VALUES (:vehicle_id, CAST(:changed_at AS timestamp), :zone_id, :status)
ON CONFLICT (vehicle_id, changed_at) DO UPDATE SET zone_id = EXCLUDED.zone_id, status = EXCLUDED.status
