mock_provider "aws" {
  mock_resource "aws_glue_catalog_database" {
    defaults = {
      arn = "arn:aws:glue:us-east-1:000000000000:database/urbanmove_dev_lake"
    }
  }

  mock_data "aws_iam_policy_document" {
    defaults = {
      json = "{\"Version\":\"2012-10-17\",\"Statement\":[]}"
    }
  }
}

variables {
  bucket_name    = "urbanmove-dev-datalake-000000000000"
  database_name  = "urbanmove_dev_lake"
  workgroup_name = "urbanmove-dev-lake"
  event_types    = ["RideStarted", "RideFinished"]
  first_day      = "2026-12-01"
}

run "the_bucket_is_private_encrypted_and_https_only" {
  command = plan

  assert {
    condition = alltrue([
      aws_s3_bucket_public_access_block.this.block_public_acls,
      aws_s3_bucket_public_access_block.this.block_public_policy,
      aws_s3_bucket_public_access_block.this.ignore_public_acls,
      aws_s3_bucket_public_access_block.this.restrict_public_buckets,
    ])
    error_message = "Every kind of public access must be blocked."
  }

  assert {
    condition     = one(one(aws_s3_bucket_server_side_encryption_configuration.this.rule).apply_server_side_encryption_by_default).sse_algorithm == "AES256"
    error_message = "Files must be encrypted at rest."
  }

  assert {
    condition = (
      length(aws_s3_bucket_policy.this) == 1 &&
      data.aws_iam_policy_document.https_only.statement[0].effect == "Deny" &&
      one(data.aws_iam_policy_document.https_only.statement[0].condition).variable == "aws:SecureTransport"
    )
    error_message = "Requests without HTTPS must be denied."
  }
}

run "events_are_kept_and_only_leftovers_expire" {
  command = plan

  assert {
    condition     = aws_s3_bucket_versioning.this.versioning_configuration[0].status == "Enabled" && !aws_s3_bucket.this.force_destroy
    error_message = "By default, events must be recoverable and the bucket must not be deleted with them."
  }

  assert {
    condition = alltrue([
      for rule in aws_s3_bucket_lifecycle_configuration.this.rule :
      length(rule.expiration) == 0 || one(rule.filter).prefix == "athena-results/"
    ])
    error_message = "Only the query results may expire, never the events."
  }
}

run "athena_finds_the_folders_that_the_functions_write" {
  command = apply

  assert {
    condition = endswith(
      aws_glue_catalog_table.trusted_events.parameters["storage.location.template"],
      "/trusted/events/day=$${day}/event_type=$${event_type}/"
    )
    error_message = "The projection must match the keys of EventFile.java."
  }

  assert {
    condition     = aws_glue_catalog_table.trusted_events.parameters["projection.event_type.values"] == "RideFinished,RideStarted"
    error_message = "Every event type must be projected."
  }

  assert {
    condition     = aws_glue_catalog_table.trusted_events.parameters["projection.day.range"] == "2026-12-01,NOW"
    error_message = "Days must be projected from the first one until today."
  }

  assert {
    condition     = !contains(keys(aws_glue_catalog_table.curated_events.parameters), "projection.enabled")
    error_message = "curated_events must use its partitions: they point to the last rebuild of each day."
  }
}

run "the_tables_have_the_columns_that_the_code_writes" {
  command = plan

  assert {
    condition = alltrue([
      for column in keys(local.trusted_columns) :
      strcontains(file("../../../architecture/validate-events/src/main/java/com/urbanmove/datalake/validate/adapters/out/TrustedEventRow.java"), "@JsonProperty(\"${column}\")")
    ])
    error_message = "Every column of trusted_events must be a field of TrustedEventRow.java."
  }

  assert {
    condition = toset(concat(keys(local.curated_columns), ["domain"])) == toset([
      for line in split("\n", regex("(?s)\\n  SELECT\\n(.*?)\\n  FROM copies", replace(file("../../../architecture/curate-events/src/main/resources/curate-events.sql"), "\r", ""))[0]) :
      regex("([a-z_]+),?$", line)[0] if can(regex("^    ([a-z_]+|.* AS [a-z_]+),?$", line))
    ])
    error_message = "The columns of curated_events must be the ones that curate-events.sql selects, plus domain, which only names the folder."
  }

  assert {
    condition = toset(keys(local.curated_telemetry_columns)) == toset([
      for line in split("\n", regex("(?s)\\n  SELECT\\n(.*?)\\n  FROM copies", replace(file("../../../architecture/curate-telemetry/src/main/resources/curate-telemetry.sql"), "\r", ""))[0]) :
      regex("([a-z_]+),?$", line)[0]
    ])
    error_message = "The columns of curated_telemetry must be the ones that curate-telemetry.sql selects."
  }
}

run "query_permissions_name_the_exact_glue_resources" {
  command = apply

  assert {
    condition = jsonencode(output.catalog_arns) == jsonencode([
      "arn:aws:glue:us-east-1:000000000000:catalog",
      "arn:aws:glue:us-east-1:000000000000:database/urbanmove_dev_lake",
      "arn:aws:glue:us-east-1:000000000000:table/urbanmove_dev_lake/*",
    ])
    error_message = "Only this database and its tables may be reachable."
  }

  assert {
    condition     = output.default_database_arns[1] == "arn:aws:glue:us-east-1:000000000000:database/default"
    error_message = "Athena needs to look up the default database."
  }
}

run "queries_cannot_read_without_limit" {
  command = plan

  assert {
    condition = (
      aws_athena_workgroup.this.configuration[0].enforce_workgroup_configuration &&
      aws_athena_workgroup.this.configuration[0].bytes_scanned_cutoff_per_query == 1073741824
    )
    error_message = "The workgroup must impose a limit of 1 GB per query."
  }
}

run "rejects_a_database_name_that_athena_would_need_to_quote" {
  command = plan

  variables {
    database_name = "urbanmove-test"
  }

  expect_failures = [var.database_name]
}

run "rejects_a_first_day_that_is_not_a_date" {
  command = plan

  variables {
    first_day = "December"
  }

  expect_failures = [var.first_day]
}
