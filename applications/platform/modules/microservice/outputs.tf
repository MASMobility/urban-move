output "table_name" {
  description = "Name of the service's table, or null when it owns none."
  value       = var.table == null ? null : module.table[0].name
}

output "outbox_pipe_arn" {
  description = "ARN of the outbox Pipe, or null when the service owns no table."
  value       = var.table == null ? null : module.outbox[0].pipe_arn
}

output "consumer_queues" {
  description = "Queue URL and DLQ ARN of each SQS consumer of the service."
  value       = { for k, m in module.consumer : k => { queue_url = m.queue_url, dlq_arn = m.dlq_arn } }
}
