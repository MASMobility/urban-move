UNWIND $rides AS ride
MATCH (origin:Zone {zoneId: ride.from}), (destination:Zone {zoneId: ride.to})
MERGE (origin)-[trip:RIDE {rideId: ride.rideId}]->(destination)
SET trip.vehicleId = ride.vehicleId,
  trip.userId = ride.userId,
  trip.day = ride.day,
  trip.startedAt = ride.startedAt,
  trip.finishedAt = ride.finishedAt,
  trip.durationMin = ride.durationMin,
  trip.costCents = ride.costCents,
  trip.distanceKm = ride.distanceKm
