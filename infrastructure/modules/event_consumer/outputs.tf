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
  description = "Dead-letter queue ARN (TF-05 puts an alarm on it; replay reads from it)."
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
