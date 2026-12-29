output "function_name" {
  description = "Lambda function name."
  value       = module.consumer.function_name
}

output "function_arn" {
  description = "Lambda function ARN."
  value       = module.consumer.function_arn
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

output "dlq_alarm_arn" {
  description = "CloudWatch alarm on the DLQ."
  value       = module.consumer.dlq_alarm_arn
}

output "queue_arn" {
  description = "Queue ARN for the bucket notification. It is known only once S3 is allowed to write to the queue, which S3 checks."
  value       = module.consumer.queue_arn
  depends_on  = [aws_sqs_queue_policy.this]
}
