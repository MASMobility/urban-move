output "name" {
  description = "Bus name, for event_consumer rules and PUBLISH targets."
  value       = aws_cloudwatch_event_bus.this.name
}

output "arn" {
  description = "Bus ARN, for events:PutEvents permissions and Pipes targets."
  value       = aws_cloudwatch_event_bus.this.arn
}

output "archive_arn" {
  description = "Archive ARN, or null when disabled."
  value       = try(aws_cloudwatch_event_archive.this[0].arn, null)
}
