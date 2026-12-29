locals {
  bytes_per_gigabyte = 1073741824

  athena_results_prefix = "athena-results/"

  catalog_arn = replace(aws_glue_catalog_database.this.arn, "database/${var.database_name}", "catalog")

  trusted_columns = {
    event_id       = "string"
    schema_version = "int"
    occurred_at    = "string"
    producer       = "string"
    correlation_id = "string"
    causation_id   = "string"
    data           = "string"
  }

  curated_columns = {
    event_id       = "string"
    event_type     = "string"
    event_domain   = "string"
    schema_version = "int"
    occurred_at    = "timestamp"
    producer       = "string"
    correlation_id = "string"
    causation_id   = "string"
    user_id        = "string"
    vehicle_id     = "string"
    reservation_id = "string"
    ride_id        = "string"
    order_id       = "string"
    zone_id        = "string"
    from_zone_id   = "string"
    to_zone_id     = "string"
    vehicle_type   = "string"
    status         = "string"
    reason         = "string"
    task_type      = "string"
    duration_min   = "double"
    cost_amount    = "double"
    data           = "string"
  }
}

resource "aws_s3_bucket" "this" {
  bucket        = var.bucket_name
  force_destroy = var.force_destroy
  tags          = var.tags
}

resource "aws_s3_bucket_public_access_block" "this" {
  bucket = aws_s3_bucket.this.id

  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_s3_bucket_server_side_encryption_configuration" "this" {
  bucket = aws_s3_bucket.this.id

  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
  }
}

resource "aws_s3_bucket_versioning" "this" {
  bucket = aws_s3_bucket.this.id

  versioning_configuration {
    status = "Enabled"
  }
}

data "aws_iam_policy_document" "https_only" {
  statement {
    sid       = "DenyPlainHttp"
    effect    = "Deny"
    actions   = ["s3:*"]
    resources = [aws_s3_bucket.this.arn, "${aws_s3_bucket.this.arn}/*"]

    principals {
      type        = "*"
      identifiers = ["*"]
    }

    condition {
      test     = "Bool"
      variable = "aws:SecureTransport"
      values   = ["false"]
    }
  }
}

resource "aws_s3_bucket_policy" "this" {
  count = var.https_only ? 1 : 0

  bucket = aws_s3_bucket.this.id
  policy = data.aws_iam_policy_document.https_only.json

  depends_on = [aws_s3_bucket_public_access_block.this]
}

resource "aws_s3_bucket_lifecycle_configuration" "this" {
  bucket = aws_s3_bucket.this.id

  rule {
    id     = "delete-query-results"
    status = "Enabled"

    filter {
      prefix = local.athena_results_prefix
    }

    expiration {
      days = var.athena_results_retention_days
    }
  }

  rule {
    id     = "delete-replaced-files"
    status = "Enabled"

    filter {}

    noncurrent_version_expiration {
      noncurrent_days = var.replaced_files_retention_days
    }

    abort_incomplete_multipart_upload {
      days_after_initiation = 1
    }
  }

  depends_on = [aws_s3_bucket_versioning.this]
}

resource "aws_glue_catalog_database" "this" {
  name = var.database_name
  tags = var.tags
}

resource "aws_glue_catalog_table" "trusted_events" {
  name          = "trusted_events"
  description   = "Valid events, as JSON. May hold the same event more than once."
  database_name = aws_glue_catalog_database.this.name
  table_type    = "EXTERNAL_TABLE"

  parameters = {
    "classification"               = "json"
    "projection.enabled"           = "true"
    "projection.day.type"          = "date"
    "projection.day.format"        = "yyyy-MM-dd"
    "projection.day.range"         = "${var.first_day},NOW"
    "projection.event_type.type"   = "enum"
    "projection.event_type.values" = join(",", sort(var.event_types))
    "storage.location.template"    = "s3://${aws_s3_bucket.this.id}/trusted/events/day=$${day}/event_type=$${event_type}/"
  }

  partition_keys {
    name = "day"
    type = "string"
  }

  partition_keys {
    name = "event_type"
    type = "string"
  }

  storage_descriptor {
    location      = "s3://${aws_s3_bucket.this.id}/trusted/events/"
    input_format  = "org.apache.hadoop.mapred.TextInputFormat"
    output_format = "org.apache.hadoop.hive.ql.io.HiveIgnoreKeyTextOutputFormat"

    ser_de_info {
      serialization_library = "org.openx.data.jsonserde.JsonSerDe"
    }

    dynamic "columns" {
      for_each = local.trusted_columns

      content {
        name = columns.key
        type = columns.value
      }
    }
  }
}

resource "aws_glue_catalog_table" "curated_events" {
  name          = "curated_events"
  description   = "Every event once, as Parquet. Each partition points to the last rebuild of its day."
  database_name = aws_glue_catalog_database.this.name
  table_type    = "EXTERNAL_TABLE"

  parameters = {
    "classification" = "parquet"
  }

  partition_keys {
    name = "day"
    type = "string"
  }

  storage_descriptor {
    location      = "s3://${aws_s3_bucket.this.id}/curated/events/"
    input_format  = "org.apache.hadoop.hive.ql.io.parquet.MapredParquetInputFormat"
    output_format = "org.apache.hadoop.hive.ql.io.parquet.MapredParquetOutputFormat"

    ser_de_info {
      serialization_library = "org.apache.hadoop.hive.ql.io.parquet.serde.ParquetHiveSerDe"
    }

    dynamic "columns" {
      for_each = local.curated_columns

      content {
        name = columns.key
        type = columns.value
      }
    }
  }
}

resource "aws_athena_workgroup" "this" {
  name          = var.workgroup_name
  force_destroy = var.force_destroy
  tags          = var.tags

  configuration {
    enforce_workgroup_configuration    = true
    publish_cloudwatch_metrics_enabled = true
    bytes_scanned_cutoff_per_query     = var.max_gigabytes_per_query * local.bytes_per_gigabyte

    engine_version {
      selected_engine_version = "Athena engine version 3"
    }

    result_configuration {
      output_location = "s3://${aws_s3_bucket.this.id}/${local.athena_results_prefix}"

      encryption_configuration {
        encryption_option = "SSE_S3"
      }
    }
  }
}
