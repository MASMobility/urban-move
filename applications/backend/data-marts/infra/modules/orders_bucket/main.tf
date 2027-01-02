locals {
  only_partition = "snapshot"

  catalog_arn = replace(aws_glue_catalog_database.this.arn, "database/${var.database_name}", "catalog")

  formats = {
    json = {
      input_format  = "org.apache.hadoop.mapred.TextInputFormat"
      output_format = "org.apache.hadoop.hive.ql.io.HiveIgnoreKeyTextOutputFormat"
      serialization = "org.openx.data.jsonserde.JsonSerDe"
    }
    parquet = {
      input_format  = "org.apache.hadoop.hive.ql.io.parquet.MapredParquetInputFormat"
      output_format = "org.apache.hadoop.hive.ql.io.parquet.MapredParquetOutputFormat"
      serialization = "org.apache.hadoop.hive.ql.io.parquet.serde.ParquetHiveSerDe"
    }
  }

  tables = merge(
    { for name, table in local.mart_tables : name => merge(table, { format = "parquet" }) },
    { for name in ["maintenance_orders", "relocation_orders"] : "${name}_json" => {
      folder      = replace(local.mart_tables[name].folder, name, "${name}_json")
      description = "Not to be queried: the rows of ${name} before Athena converts them to Parquet."
      columns     = local.mart_tables[name].columns
      format      = "json"
    } },
  )

  mart_tables = {
    maintenance_orders = {
      folder      = "maintenance/maintenance_orders/"
      description = "One row per maintenance order: when it was opened, started, ready and closed."
      columns = {
        order_id               = "string"
        vehicle_id             = "string"
        task_type              = "string"
        reason                 = "string"
        incident_id            = "string"
        zone_id                = "string"
        status                 = "string"
        assigned_to            = "string"
        opened_at              = "timestamp"
        started_at             = "timestamp"
        ready_at               = "timestamp"
        closed_at              = "timestamp"
        minutes_out_of_service = "bigint"
      }
    }
    incidents = {
      folder      = "maintenance/incidents/"
      description = "One row per incident reported by a user or by staff."
      columns = {
        incident_id   = "string"
        vehicle_id    = "string"
        ride_id       = "string"
        category      = "string"
        reported_by   = "string"
        reporter_role = "string"
        description   = "string"
        reported_at   = "timestamp"
      }
    }
    relocation_orders = {
      folder      = "relocation/relocation_orders/"
      description = "One row per relocation order: its zones, its vehicles and how long it took."
      columns = {
        order_id              = "string"
        from_zone_id          = "string"
        to_zone_id            = "string"
        source                = "string"
        hotspot_event_id      = "string"
        vehicle_ids           = "string"
        vehicle_count         = "bigint"
        status                = "string"
        assigned_crew         = "string"
        created_at            = "timestamp"
        assigned_at           = "timestamp"
        started_at            = "timestamp"
        closed_at             = "timestamp"
        minutes_until_started = "bigint"
        minutes_moving        = "bigint"
      }
    }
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
    id     = "delete-unfinished-uploads"
    status = "Enabled"

    filter {}

    abort_incomplete_multipart_upload {
      days_after_initiation = 1
    }
  }
}

resource "aws_glue_catalog_database" "this" {
  name = var.database_name
  tags = var.tags
}

resource "aws_glue_catalog_table" "this" {
  for_each = local.tables

  name          = each.key
  description   = "${each.value.description} Its only partition points to the last rebuild."
  database_name = aws_glue_catalog_database.this.name
  table_type    = "EXTERNAL_TABLE"

  parameters = {
    "classification" = each.value.format
  }

  partition_keys {
    name = local.only_partition
    type = "string"
  }

  storage_descriptor {
    location      = "s3://${aws_s3_bucket.this.id}/${each.value.folder}"
    input_format  = local.formats[each.value.format].input_format
    output_format = local.formats[each.value.format].output_format

    ser_de_info {
      serialization_library = local.formats[each.value.format].serialization
    }

    dynamic "columns" {
      for_each = each.value.columns

      content {
        name = columns.key
        type = columns.value
      }
    }
  }
}
