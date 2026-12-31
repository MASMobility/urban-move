package com.urbanmove.datamarts.rides.adapters.out;

import com.urbanmove.datamarts.rides.domain.model.FinishedRide;
import java.math.BigDecimal;

record RideEdge(
    String rideId,
    String from,
    String to,
    String vehicleId,
    String userId,
    String day,
    String startedAt,
    String finishedAt,
    BigDecimal durationMin,
    long costCents,
    BigDecimal distanceKm) {

  static RideEdge of(FinishedRide ride) {
    return new RideEdge(
        ride.rideId(),
        ride.fromZoneId(),
        ride.toZoneId(),
        ride.vehicleId(),
        ride.userId(),
        ride.day().toString(),
        ride.startedAt().toString(),
        ride.finishedAt().toString(),
        ride.durationMin(),
        ride.costCents(),
        ride.distanceKm().orElse(null));
  }
}
