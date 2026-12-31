output "endpoint" {
  description = "Address and port of the cluster."
  value       = "${aws_neptune_cluster.this.endpoint}:${var.port}"

  depends_on = [aws_neptune_cluster_instance.writer]
}

output "data_arn" {
  description = "ARN of the data of the cluster, for the permissions to query it."
  value       = "arn:aws:neptune-db:${data.aws_region.current.name}:${data.aws_caller_identity.current.account_id}:${aws_neptune_cluster.this.cluster_resource_id}/*"
}
