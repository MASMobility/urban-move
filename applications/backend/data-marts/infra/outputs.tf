output "tables" {
  description = "DynamoDB table of each mart that uses it, by its name in functions.json."
  value       = { for name, table in module.dynamodb_table : name => table.name }
}

output "aurora" {
  description = "Aurora cluster of the Fleet mart, to query it with the RDS query editor or the Data API."
  value       = module.aurora
}

output "neptune" {
  description = "Neptune cluster of the Rides mart. It only answers from inside the private network."
  value       = module.neptune
}

output "orders" {
  description = "Bucket and Glue database of the Maintenance and Relocation marts."
  value       = { bucket = module.orders.bucket_name, database = module.orders.database_name }
}
