output "function_name" {
  description = "Lambda function name."
  value       = aws_lambda_function.this.function_name
}

output "function_arn" {
  description = "Lambda function ARN, without version. Triggers use alias_arn."
  value       = aws_lambda_function.this.arn
}

output "alias_name" {
  description = "Alias that points to the latest published version; invoke permissions need it as qualifier."
  value       = aws_lambda_alias.live.name
}

output "alias_arn" {
  description = "ARN of that alias. Every trigger calls it, because SnapStart only works on published versions."
  value       = aws_lambda_alias.live.arn
}

output "invoke_arn" {
  description = "ARN API Gateway uses to invoke the function, through its alias."
  value       = aws_lambda_alias.live.invoke_arn
}

output "role_arn" {
  description = "Execution role in use (created or passed in)."
  value       = local.role_arn
}

output "role_name" {
  description = "Name of the role this module created, or null when role_arn was passed in."
  value       = local.create_role ? aws_iam_role.this[0].name : null
}

output "log_group_name" {
  description = "CloudWatch log group of the function."
  value       = aws_cloudwatch_log_group.this.name
}
