  SELECT
    json_extract_scalar(data, '$.incidentId') AS incident_id,
    min_by(vehicle_id, occurred_at) AS vehicle_id,
    min_by(ride_id, occurred_at) AS ride_id,
    min_by(json_extract_scalar(data, '$.category'), occurred_at) AS category,
    min_by(json_extract_scalar(data, '$.reportedBy'), occurred_at) AS reported_by,
    min_by(json_extract_scalar(data, '$.reporterRole'), occurred_at) AS reporter_role,
    min_by(json_extract_scalar(data, '$.description'), occurred_at) AS description,
    min(occurred_at) AS reported_at
  FROM "{{database}}"."curated_events"
  WHERE event_type = 'IncidentReported'
  GROUP BY json_extract_scalar(data, '$.incidentId')
