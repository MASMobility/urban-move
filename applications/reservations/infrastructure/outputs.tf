output "table_name" {
  description = "Name of the service's table."
  value       = module.microservice.table_name
}

output "outbox_pipe_arn" {
  description = "ARN of the service's outbox Pipe."
  value       = module.microservice.outbox_pipe_arn
}

output "consumer_queues" {
  description = "Queue URL and DLQ ARN of each SQS consumer of the service."
  value       = module.microservice.consumer_queues
}
