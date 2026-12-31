DELETE FROM fleet.vehicle_days WHERE day >= CAST(:first_day AS date)
