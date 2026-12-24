output "name_prefix" {
  description = "Prefix of every resource name in this deployment."
  value       = local.name_prefix
}

output "ssm_prefix" {
  description = "SSM Parameter Store path for this deployment's secrets and config."
  value       = local.ssm_prefix
}

output "execution_role_arn" {
  description = "Shared execution role (LabRole), or null when modules create their own."
  value       = local.execution_role_arn
}

output "secret_parameter_names" {
  description = "SSM parameter names created from var.secrets (values are not shown)."
  value       = [for p in aws_ssm_parameter.secret : p.name]
}

output "api_endpoint" {
  description = "Base URL of the HTTP API."
  value       = module.api.endpoint
}

output "event_bus_name" {
  description = "Name of the domain event bus (EVENT_BUS_NAME of publishers)."
  value       = module.bus.name
}

output "event_bus_arn" {
  description = "ARN of the domain event bus."
  value       = module.bus.arn
}

output "alarms_topic_arn" {
  description = "SNS topic notified by the DLQ alarms."
  value       = aws_sns_topic.alarms.arn
}

output "consumer_queues" {
  description = "Consumer queue and DLQ URLs/ARNs, by function name."
  value       = merge(concat([for m in values(local.owned_services) : m.consumer_queues], [for m in values(module.microservice) : m.consumer_queues])...)
}

output "service_tables" {
  description = "Service table names, by owner (ADR-0003)."
  value       = { for k, m in local.owned_services : k => m.table_name }
}

output "outbox_pipes" {
  description = "Outbox Pipe ARN of each service table."
  value       = { for k, m in local.owned_services : k => m.outbox_pipe_arn }
}
