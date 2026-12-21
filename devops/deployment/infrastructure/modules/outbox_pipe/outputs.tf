output "pipe_arn" {
  description = "Pipe ARN."
  value       = aws_pipes_pipe.this.arn
}

output "dlq_arn" {
  description = "Dead-letter queue of records that could not be published."
  value       = aws_sqs_queue.dlq.arn
}

output "role_arn" {
  description = "Role the Pipe runs with."
  value       = aws_pipes_pipe.this.role_arn
}
