# Creates the per-person bucket that stores the Terraform state of the
# environments (envs/*). Each person deploys in their own session/account, so
# each one has their own bucket; nothing is shared but the code (ADR-0002).
# Locking uses S3 native lockfiles (use_lockfile), so no DynamoDB table is needed.

provider "aws" {
  region = var.region

  # AWS Emulator: endpoint comes from AWS_ENDPOINT_URL (https://127.0.0.1:9297, ADR-0008).
  skip_credentials_validation = var.target == "emulator"
  skip_requesting_account_id  = var.target == "emulator"
  s3_use_path_style           = var.target == "emulator"

  default_tags {
    tags = {
      Project   = "urbanmove"
      Owner     = var.owner
      Stack     = "bootstrap"
      ManagedBy = "terraform"
    }
  }
}

data "aws_caller_identity" "current" {}

locals {
  # Bucket names are global: the account id keeps them unique.
  bucket_name = "urbanmove-tfstate-${var.owner}-${data.aws_caller_identity.current.account_id}"
}

resource "aws_s3_bucket" "state" {
  bucket        = local.bucket_name
  force_destroy = var.force_destroy
}

resource "aws_s3_bucket_versioning" "state" {
  bucket = aws_s3_bucket.state.id

  versioning_configuration {
    status = "Enabled"
  }
}

resource "aws_s3_bucket_server_side_encryption_configuration" "state" {
  bucket = aws_s3_bucket.state.id

  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
  }
}

resource "aws_s3_bucket_public_access_block" "state" {
  bucket = aws_s3_bucket.state.id

  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}
