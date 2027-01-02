locals {
  curated_telemetry_columns = {
    event_id      = "string"
    vehicle_id    = "string"
    recorded_at   = "timestamp"
    latitude      = "double"
    longitude     = "double"
    battery_level = "int"
    speed_kmh     = "double"
    odometer_km   = "double"
    fault_codes   = "array<string>"
  }
}

resource "aws_glue_catalog_table" "curated_telemetry" {
  name          = "curated_telemetry"
  description   = "Every reading once, as Parquet. Each partition points to the last rebuild of its day."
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
    location      = "s3://${aws_s3_bucket.this.id}/curated/telemetry/"
    input_format  = "org.apache.hadoop.hive.ql.io.parquet.MapredParquetInputFormat"
    output_format = "org.apache.hadoop.hive.ql.io.parquet.MapredParquetOutputFormat"

    ser_de_info {
      serialization_library = "org.apache.hadoop.hive.ql.io.parquet.serde.ParquetHiveSerDe"
    }

    dynamic "columns" {
      for_each = local.curated_telemetry_columns

      content {
        name = columns.key
        type = columns.value
      }
    }
  }
}
