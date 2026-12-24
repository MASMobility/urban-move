output "state_bucket" {
  description = "Bucket to put in envs/<env>/backend.hcl."
  value       = aws_s3_bucket.state.bucket
}

output "backend_hcl" {
  description = "Ready-to-paste content for envs/dev/backend.hcl."
  value       = <<-EOT
    bucket       = "${aws_s3_bucket.state.bucket}"
    key          = "dev/terraform.tfstate"
    region       = "${var.region}"
    encrypt      = true
    use_lockfile = true
  EOT
}
