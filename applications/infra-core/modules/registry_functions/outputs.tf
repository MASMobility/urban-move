output "registered" {
  description = "Deployed functions, as they are in functions.json."
  value       = local.own_functions
}

output "routes" {
  description = "Route of the API that starts each HTTP function."
  value       = { for name, f in local.routes : name => "${f.trigger.method} ${f.trigger.path}" }
}

output "consumer_queues" {
  description = "Queue and DLQ of each function that consumes bus events."
  value       = { for name, m in module.bus_consumer : name => { queue_url = m.queue_url, dlq_arn = m.dlq_arn } }
}

output "object_queues" {
  description = "Queue that S3 must notify for each function that new files start, and the folder of those files."
  value = {
    for name, m in module.object_consumer :
    name => { queue_arn = m.queue_arn, prefix = try(local.object_consumers[name].trigger.prefix, "") }
  }
}
