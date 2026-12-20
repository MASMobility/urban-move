output "name" {
  description = "Table name."
  value       = module.table.name
}

output "arn" {
  description = "Table ARN."
  value       = module.table.arn
}

output "index_arns" {
  description = "ARN pattern of the table's indexes."
  value       = module.table.index_arns
}

output "pipe_arn" {
  description = "Pipe that publishes the events written in the table."
  value       = module.outbox.pipe_arn
}
