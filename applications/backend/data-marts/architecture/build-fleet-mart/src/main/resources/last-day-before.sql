SELECT CAST(max(day) AS text) AS day FROM fleet.vehicle_days WHERE day < CAST(:day AS date)
