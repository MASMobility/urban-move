output "table_name" {
  description = "Table of the service (ADR-0003)."
  value       = module.table.name
}

output "outbox_pipe_arn" {
  description = "Pipe that publishes the events written in the table."
  value       = module.table.pipe_arn
}

output "consumer_queues" {
  description = "Queue and DLQ of each function that consumes bus events."
  value       = module.functions.consumer_queues
}
