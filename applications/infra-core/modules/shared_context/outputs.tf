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

output "packages_bucket" {
  description = "Bucket the jars are uploaded to."
  value       = local.infra_core.packages_bucket
}

output "api_id" {
  description = "Id of the HTTP API that receives the routes of every component."
  value       = local.infra_core.api_id
}

output "api_execution_arn" {
  description = "Execution ARN of the HTTP API, to let it invoke each Lambda."
  value       = local.infra_core.api_execution_arn
}

output "jwt_authorizer_id" {
  description = "Authorizer that checks the Cognito tokens on every route that is not public."
  value       = local.infra_core.jwt_authorizer_id
}

output "user_pool_id" {
  description = "Id of the Cognito user pool."
  value       = local.infra_core.user_pool_id
}

output "user_pool_arn" {
  description = "ARN of the Cognito user pool."
  value       = local.infra_core.user_pool_arn
}

output "user_pool_client_id" {
  description = "Id of the app client that signs people in."
  value       = local.infra_core.user_pool_client_id
}

output "sign_up_client_id" {
  description = "Id of the app client that only creates and confirms accounts."
  value       = local.infra_core.sign_up_client_id
}
