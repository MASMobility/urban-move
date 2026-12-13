output "name" {
  description = "Table name."
  value       = aws_dynamodb_table.this.name
}

output "arn" {
  description = "Table ARN."
  value       = aws_dynamodb_table.this.arn
}

output "index_arns" {
  description = "ARNs of the GSIs (\"<table arn>/index/*\"), for Query permissions."
  value       = "${aws_dynamodb_table.this.arn}/index/*"
}

output "stream_arn" {
  description = "Stream ARN, or null when streams are off."
  value       = var.stream_view_type == null ? null : aws_dynamodb_table.this.stream_arn
}
