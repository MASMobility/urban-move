output "function_name" {
  description = "Lambda function name."
  value       = module.consumer.function_name
}

output "function_arn" {
  description = "Lambda function ARN."
  value       = module.consumer.function_arn
}

output "queue_arn" {
  description = "Consumer queue ARN."
  value       = module.consumer.queue_arn
}

output "queue_url" {
  description = "Consumer queue URL."
  value       = module.consumer.queue_url
}

output "dlq_arn" {
  description = "Dead-letter queue ARN (it has an alarm; replay reads from it)."
  value       = module.consumer.dlq_arn
}

output "dlq_name" {
  description = "Dead-letter queue name, for CloudWatch alarms."
  value       = module.consumer.dlq_name
}

output "rule_arn" {
  description = "EventBridge rule ARN."
  value       = aws_cloudwatch_event_rule.this.arn
}

output "dlq_alarm_arn" {
  description = "CloudWatch alarm on the DLQ."
  value       = module.consumer.dlq_alarm_arn
}
