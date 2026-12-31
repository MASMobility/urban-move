output "api_queues" {
  description = "Queue and DLQ of each function whose messages come from an API route."
  value       = module.functions.api_queues
}

output "consumer_queues" {
  description = "Queue and DLQ of each function that consumes bus events."
  value       = module.functions.consumer_queues
}
