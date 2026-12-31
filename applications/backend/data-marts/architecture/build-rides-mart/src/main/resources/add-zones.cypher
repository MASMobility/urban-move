UNWIND $zones AS zoneId
MERGE (:Zone {zoneId: zoneId})
