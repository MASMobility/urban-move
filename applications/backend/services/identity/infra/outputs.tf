output "routes" {
  description = "Route of the API that starts each function."
  value       = module.functions.routes
}

output "consumer_queues" {
  description = "Queue and DLQ of each function that consumes bus events."
  value       = module.functions.consumer_queues
}
