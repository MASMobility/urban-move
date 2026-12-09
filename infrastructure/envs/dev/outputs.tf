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
