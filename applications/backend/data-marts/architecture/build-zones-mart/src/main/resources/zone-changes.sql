SELECT zone_id, occurred_at, data
FROM "{{database}}"."curated_events"
WHERE day IN ({{days}})
  AND event_type = 'ZoneChanged'
