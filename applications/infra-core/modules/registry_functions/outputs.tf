output "registered" {
  description = "Deployed functions, as they are in functions.json."
  value       = local.own_functions
}

output "consumer_queues" {
  description = "Queue and DLQ of each function that consumes bus events."
  value       = { for name, m in module.bus_consumer : name => { queue_url = m.queue_url, dlq_arn = m.dlq_arn } }
}

output "api_queues" {
  description = "Queue and DLQ of each function whose messages come from an API route."
  value       = { for name, m in module.api_consumer : name => { queue_url = m.queue_url, dlq_arn = m.dlq_arn } }
}

output "object_queues" {
  description = "Queue that S3 must notify for each function that new files start, and the folder of those files."
  value = {
    for name, m in module.object_consumer :
    name => { queue_arn = m.queue_arn, prefix = try(local.object_consumers[name].trigger.prefix, "") }
  }
}
