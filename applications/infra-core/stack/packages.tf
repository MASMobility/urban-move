data "aws_caller_identity" "current" {}

resource "aws_s3_bucket" "packages" {
  bucket        = "${local.name_prefix}-packages-${data.aws_caller_identity.current.account_id}"
  force_destroy = true
}

resource "aws_s3_bucket_public_access_block" "packages" {
  bucket = aws_s3_bucket.packages.id

  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}
