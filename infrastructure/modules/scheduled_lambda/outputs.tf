output "function_name" {
  description = "Lambda function name."
  value       = module.function.function_name
}

output "function_arn" {
  description = "Lambda function ARN."
  value       = module.function.function_arn
}

output "rule_arn" {
  description = "Scheduled rule ARN."
  value       = aws_cloudwatch_event_rule.this.arn
}
