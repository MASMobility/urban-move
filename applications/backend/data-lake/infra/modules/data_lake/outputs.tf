output "bucket_name" {
  description = "Data lake bucket."
  value       = aws_s3_bucket.this.id
}

output "bucket_arn" {
  description = "Data lake bucket ARN."
  value       = aws_s3_bucket.this.arn
}

output "database_name" {
  description = "Glue database with trusted_events, curated_events and curated_telemetry."
  value       = aws_glue_catalog_database.this.name
}

output "catalog_arns" {
  description = "What a query needs to read in Glue: the catalog, the database and its tables."
  value = [
    local.catalog_arn,
    aws_glue_catalog_database.this.arn,
    replace(local.catalog_arn, "/:catalog$/", ":table/${var.database_name}/*"),
  ]
}

output "default_database_arns" {
  description = "The catalog and its default database, which Athena also looks up before it runs any query."
  value       = [local.catalog_arn, replace(local.catalog_arn, "/:catalog$/", ":database/default")]
}

output "workgroup_name" {
  description = "Athena workgroup."
  value       = aws_athena_workgroup.this.name
}

output "workgroup_arn" {
  description = "Athena workgroup ARN."
  value       = aws_athena_workgroup.this.arn
}

output "athena_results_prefix" {
  description = "Folder of the bucket where Athena leaves the results. Whoever runs a query writes and reads it."
  value       = local.athena_results_prefix
}
