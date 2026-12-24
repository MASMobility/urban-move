output "table_name" {
  description = "Mart table name (readers get it from here)."
  value       = module.table.name
}

output "table_arn" {
  description = "Mart table ARN, for read permissions of the services that query it."
  value       = module.table.arn
}

output "index_arns" {
  description = "Mart GSI ARNs, for Query permissions."
  value       = module.table.index_arns
}

output "function_name" {
  description = "Builder Lambda name."
  value       = module.consumer.function_name
}

output "queue_arn" {
  description = "Builder queue ARN."
  value       = module.consumer.queue_arn
}

output "dlq_arn" {
  description = "Builder DLQ ARN."
  value       = module.consumer.dlq_arn
}

output "dlq_name" {
  description = "Builder DLQ name, for alarms."
  value       = module.consumer.dlq_name
}
