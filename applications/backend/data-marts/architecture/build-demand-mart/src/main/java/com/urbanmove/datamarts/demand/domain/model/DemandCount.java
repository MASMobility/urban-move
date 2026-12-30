package com.urbanmove.datamarts.demand.domain.model;

public record DemandCount(ZoneHour zoneHour, String vehicleType, VehicleMovements movements) {}
