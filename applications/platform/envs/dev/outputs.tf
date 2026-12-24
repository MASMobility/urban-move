output "name_prefix" {
  description = "Prefix of every resource name in this deployment."
  value       = module.urbanmove.name_prefix
}

output "ssm_prefix" {
  description = "SSM Parameter Store path for this deployment's secrets and config."
  value       = module.urbanmove.ssm_prefix
}

output "execution_role_arn" {
  description = "Shared execution role (LabRole), or null when modules create their own."
  value       = module.urbanmove.execution_role_arn
}

output "secret_parameter_names" {
  description = "SSM parameter names created from var.secrets (values are not shown)."
  value       = module.urbanmove.secret_parameter_names
}

output "api_endpoint" {
  description = "Base URL of the HTTP API."
  value       = module.urbanmove.api_endpoint
}

output "event_bus_name" {
  description = "Name of the domain event bus (EVENT_BUS_NAME of publishers)."
  value       = module.urbanmove.event_bus_name
}

output "event_bus_arn" {
  description = "ARN of the domain event bus."
  value       = module.urbanmove.event_bus_arn
}

output "alarms_topic_arn" {
  description = "SNS topic notified by the DLQ alarms."
  value       = module.urbanmove.alarms_topic_arn
}

output "consumer_queues" {
  description = "Consumer queue and DLQ URLs/ARNs, by function name."
  value       = module.urbanmove.consumer_queues
}

output "service_tables" {
  description = "Service table names, by owner (ADR-0003)."
  value       = module.urbanmove.service_tables
}

output "outbox_pipes" {
  description = "Outbox Pipe ARN of each service table."
  value       = module.urbanmove.outbox_pipes
}
