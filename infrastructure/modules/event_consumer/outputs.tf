output "function_name" {
  description = "Lambda function name."
  value       = module.function.function_name
}

output "function_arn" {
  description = "Lambda function ARN."
  value       = module.function.function_arn
}

output "queue_arn" {
  description = "Consumer queue ARN."
  value       = aws_sqs_queue.this.arn
}

output "queue_url" {
  description = "Consumer queue URL."
  value       = aws_sqs_queue.this.id
}

output "dlq_arn" {
  description = "Dead-letter queue ARN (it has an alarm; replay reads from it)."
  value       = aws_sqs_queue.dlq.arn
}

output "dlq_name" {
  description = "Dead-letter queue name, for CloudWatch alarms."
  value       = aws_sqs_queue.dlq.name
}

output "rule_arn" {
  description = "EventBridge rule ARN."
  value       = aws_cloudwatch_event_rule.this.arn
}

output "dlq_alarm_arn" {
  description = "CloudWatch alarm on the DLQ."
  value       = aws_cloudwatch_metric_alarm.dlq.arn
}
