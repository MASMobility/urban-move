INSERT INTO fleet.vehicle_days (
  day, vehicle_id, vehicle_type, model, serial_number, purchased_on, zone_id, status, status_since, low_battery, status_after_ride
) VALUES (
  CAST(:day AS date), :vehicle_id, :vehicle_type, :model, :serial_number, CAST(:purchased_on AS date), :zone_id, :status,
  CAST(:status_since AS timestamp), :low_battery, :status_after_ride
)
