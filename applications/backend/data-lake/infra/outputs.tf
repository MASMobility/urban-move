output "data_lake" {
  description = "Data lake bucket, Glue database and Athena workgroup, to query it from the console."
  value = {
    bucket    = module.lake.bucket_name
    database  = module.lake.database_name
    workgroup = module.lake.workgroup_name
  }
}

output "consumer_queues" {
  description = "Queue and DLQ of each function that consumes bus events."
  value       = module.functions.consumer_queues
}
