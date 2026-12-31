package com.urbanmove.datamarts.fleet.domain.model;

import java.time.LocalDate;

public record VehicleIdentity(
    String vehicleId, String type, String model, String serialNumber, LocalDate purchasedOn) {}
