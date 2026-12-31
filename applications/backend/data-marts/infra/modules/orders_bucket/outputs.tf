output "bucket_name" {
  description = "Bucket of the orders."
  value       = aws_s3_bucket.this.id
}

output "bucket_arn" {
  description = "Its ARN."
  value       = aws_s3_bucket.this.arn
}

output "database_name" {
  description = "Glue database with maintenance_orders, incidents and relocation_orders."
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
