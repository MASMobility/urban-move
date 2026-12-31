DELETE FROM fleet.vehicle_changes WHERE changed_at >= CAST(:first_day AS timestamp)
