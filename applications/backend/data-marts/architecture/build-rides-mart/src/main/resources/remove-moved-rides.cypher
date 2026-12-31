UNWIND $rides AS ride
MATCH (origin:Zone)-[old:RIDE {rideId: ride.rideId}]->(destination:Zone)
WHERE origin.zoneId <> ride.from OR destination.zoneId <> ride.to
DELETE old
