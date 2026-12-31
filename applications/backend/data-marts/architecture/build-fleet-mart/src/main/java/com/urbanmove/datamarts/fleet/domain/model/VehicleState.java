package com.urbanmove.datamarts.fleet.domain.model;

import java.time.Instant;

public record VehicleState(
    VehicleIdentity identity,
    String zoneId,
    VehicleStatus status,
    Instant statusSince,
    boolean lowBattery,
    VehicleStatus statusAfterRide) {

  public static VehicleState onTheStreet(VehicleIdentity identity, String zoneId, Instant since) {
    return new VehicleState(
        identity, zoneId, VehicleStatus.AVAILABLE, since, false, VehicleStatus.AVAILABLE);
  }

  public boolean hasTheStatusAndZoneOf(VehicleState other) {
    return status == other.status && zoneId.equals(other.zoneId);
  }

  public VehicleState withLowBattery(boolean low) {
    return new VehicleState(identity, zoneId, status, statusSince, low, statusAfterRide);
  }

  public VehicleState withStatusAfterRide(VehicleStatus next) {
    return new VehicleState(identity, zoneId, status, statusSince, lowBattery, next);
  }

  public VehicleState movedTo(String zone) {
    return new VehicleState(identity, zone, status, statusSince, lowBattery, statusAfterRide);
  }

  public VehicleState withStatus(VehicleStatus next, Instant since) {
    return new VehicleState(
        identity,
        zoneId,
        next,
        next == status ? statusSince : since,
        lowBattery,
        VehicleStatus.AVAILABLE);
  }
}
