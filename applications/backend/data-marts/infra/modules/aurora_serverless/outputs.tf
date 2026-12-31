output "cluster_arn" {
  description = "Cluster ARN, which every Data API call needs."
  value       = aws_rds_cluster.this.arn

  depends_on = [aws_rds_cluster_instance.writer]
}

output "secret_arn" {
  description = "Secret with the user and password, created and rotated by AWS. Its content is never in the Terraform state."
  value       = aws_rds_cluster.this.master_user_secret[0].secret_arn
}

output "database_name" {
  description = "Database of the marts."
  value       = aws_rds_cluster.this.database_name
}
