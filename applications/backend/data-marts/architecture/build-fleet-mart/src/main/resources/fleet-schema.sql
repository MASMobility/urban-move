CREATE SCHEMA IF NOT EXISTS fleet;

CREATE TABLE IF NOT EXISTS fleet.vehicle_days (
  day date NOT NULL,
  vehicle_id text NOT NULL,
  vehicle_type text NOT NULL,
  model text NOT NULL,
  serial_number text NOT NULL,
  purchased_on date NOT NULL,
  zone_id text NOT NULL,
  status text NOT NULL,
  status_since timestamp NOT NULL,
  low_battery boolean NOT NULL,
  status_after_ride text NOT NULL,
  PRIMARY KEY (day, vehicle_id)
);

CREATE INDEX IF NOT EXISTS vehicle_days_by_zone ON fleet.vehicle_days (day, zone_id, status);

CREATE TABLE IF NOT EXISTS fleet.vehicle_changes (
  vehicle_id text NOT NULL,
  changed_at timestamp NOT NULL,
  zone_id text NOT NULL,
  status text NOT NULL,
  PRIMARY KEY (vehicle_id, changed_at)
);
