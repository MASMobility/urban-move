package com.urbanmove.shared;

public final class SampleEvent {

  private SampleEvent() {}

  public static String rideFinished(String eventId, String occurredAt) {
    return """
        {"version":"0","id":"bus-%1$s","detail-type":"RideFinished","source":"urbanmove.rides",\
        "account":"000000000000","time":"2026-12-13T10:00:05Z","region":"us-east-1","resources":[],\
        "detail":{"metadata":{"eventId":"%1$s","eventType":"RideFinished","schemaVersion":1,\
        "occurredAt":"%2$s","producer":"rides","correlationId":"flow-1","causationId":null},\
        "data":{"rideId":"ride-1","reservationId":"res-1","userId":"user-1","vehicleId":"veh-1",\
        "startZoneId":"zone-a","endZoneId":"zone-b","endLocation":{"lat":28.1,"lng":-15.4},\
        "startedAt":"2026-12-13T09:40:00Z","finishedAt":"2026-12-13T10:00:00Z","durationMin":20,\
        "preliminaryCost":{"amountCents":350,"currency":"EUR"}}}}"""
        .formatted(eventId, occurredAt);
  }

  public static String vehicleBatteryLow(String eventId) {
    return """
        {"version":"0","id":"bus-%1$s","detail-type":"VehicleBatteryLow",\
        "source":"urbanmove.telemetry","account":"000000000000","time":"2026-12-13T10:00:05Z",\
        "region":"us-east-1","resources":[],"detail":{"metadata":{"eventId":"%1$s",\
        "eventType":"VehicleBatteryLow","schemaVersion":1,"occurredAt":"2026-12-13T10:00:00Z",\
        "producer":"telemetry","correlationId":"flow-2"},\
        "data":{"vehicleId":"veh-1","batteryLevel":12,"thresholdPct":20}}}"""
        .formatted(eventId);
  }

  public static String eventId(int number) {
    return "00000000-0000-4000-8000-%012d".formatted(number);
  }
}
