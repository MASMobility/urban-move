output "account_id" {
  description = "AWS account of this deployment."
  value       = data.aws_caller_identity.current.account_id
}

output "name_prefix" {
  description = "Prefix of every resource name in this deployment."
  value       = local.infra_core.name_prefix
}

output "execution_role_arn" {
  description = "Shared execution role (LabRole), or null when modules create their own."
  value       = local.infra_core.execution_role_arn
}

output "event_bus_name" {
  description = "Name of the domain event bus."
  value       = local.infra_core.event_bus_name
}

output "event_bus_arn" {
  description = "ARN of the domain event bus."
  value       = local.infra_core.event_bus_arn
}

output "alarms_topic_arn" {
  description = "SNS topic that every alarm notifies."
  value       = local.infra_core.alarms_topic_arn
}

output "api_id" {
  description = "Id of the HTTP API, for the components that add routes to it."
  value       = local.infra_core.api_id
}

output "device_authorizer_id" {
  description = "Authorizer that checks the key of a vehicle, or null while it does not exist."
  value       = local.infra_core.device_authorizer_id
}

output "packages_bucket" {
  description = "Bucket the jars are uploaded to."
  value       = local.infra_core.packages_bucket
}
