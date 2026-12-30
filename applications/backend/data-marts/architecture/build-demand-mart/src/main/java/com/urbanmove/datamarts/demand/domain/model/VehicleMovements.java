package com.urbanmove.datamarts.demand.domain.model;

public record VehicleMovements(long reservations, long departures, long arrivals, long alerts) {

  public static final VehicleMovements NONE = new VehicleMovements(0, 0, 0, 0);

  public long balance() {
    return arrivals - departures;
  }

  public VehicleMovements plus(VehicleMovements other) {
    return new VehicleMovements(
        reservations + other.reservations,
        departures + other.departures,
        arrivals + other.arrivals,
        alerts + other.alerts);
  }
}
