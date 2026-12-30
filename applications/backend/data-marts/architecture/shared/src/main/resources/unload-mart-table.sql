UNLOAD (
{{select}}
)
TO '{{destination}}'
WITH (format = 'PARQUET', compression = 'SNAPPY')
