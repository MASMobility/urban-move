mock_provider "aws" {
  mock_data "aws_iam_policy_document" {
    defaults = {
      json = "{\"Version\":\"2012-10-17\",\"Statement\":[]}"
    }
  }
}

variables {
  name         = "urbanmove-test-dev-fn"
  handler      = "com.urbanmove.Example::handleRequest"
  package_file = "main.tf"
}

run "creates_own_role_when_none_given" {
  command = plan

  variables {
    policy_statements = [{ actions = ["dynamodb:GetItem"], resources = ["arn:aws:dynamodb:us-east-1:000000000000:table/t"] }]
  }

  assert {
    condition     = length(aws_iam_role.this) == 1
    error_message = "A role must be created when role_arn is null."
  }

  assert {
    condition     = aws_cloudwatch_log_group.this.name == "/aws/lambda/urbanmove-test-dev-fn"
    error_message = "Log group name must follow the function name."
  }
}

run "uses_lab_role_when_given" {
  command = plan

  variables {
    role_arn = "arn:aws:iam::000000000000:role/LabRole"
  }

  assert {
    condition     = length(aws_iam_role.this) == 0 && aws_lambda_function.this.role == "arn:aws:iam::000000000000:role/LabRole"
    error_message = "LabRole must be used and no role created."
  }

  assert {
    condition     = aws_lambda_function.this.runtime == "java21" && aws_lambda_function.this.timeout == 15
    error_message = "Defaults must be java21 and 15 s."
  }
}

run "snap_start_on_a_published_version_behind_the_alias" {
  command = apply

  variables {
    role_arn   = "arn:aws:iam::000000000000:role/LabRole"
    snap_start = true
  }

  assert {
    condition     = aws_lambda_function.this.publish && aws_lambda_function.this.snap_start[0].apply_on == "PublishedVersions"
    error_message = "SnapStart needs published versions."
  }

  assert {
    condition     = aws_lambda_alias.live.function_version == aws_lambda_function.this.version && output.invoke_arn == aws_lambda_alias.live.invoke_arn
    error_message = "Callers must go through the alias of the published version."
  }
}

run "logs_in_json_and_kept_in_cloudwatch_by_default" {
  command = plan

  assert {
    condition     = aws_lambda_function.this.logging_config[0].log_format == "JSON"
    error_message = "Logs must be JSON so Athena can query fields such as correlationId."
  }

  assert {
    condition     = aws_lambda_function.this.logging_config[0].application_log_level == "INFO" && aws_lambda_function.this.logging_config[0].system_log_level == "INFO"
    error_message = "The levels must be explicit: without them, every plan publishes a new version of the function."
  }

  assert {
    condition     = length(aws_cloudwatch_log_subscription_filter.archive) == 0
    error_message = "No log archive may be created when log_archive is null."
  }
}

run "copies_every_log_line_when_log_archive_is_set" {
  command = plan

  variables {
    log_archive = {
      firehose_arn = "arn:aws:firehose:us-east-1:000000000000:deliverystream/urbanmove-test-dev-logs"
      role_arn     = "arn:aws:iam::000000000000:role/LabRole"
    }
  }

  assert {
    condition     = length(aws_cloudwatch_log_subscription_filter.archive) == 1 && aws_cloudwatch_log_subscription_filter.archive[0].filter_pattern == ""
    error_message = "Every log line must go to the Firehose when log_archive is set."
  }

  assert {
    condition     = aws_cloudwatch_log_subscription_filter.archive[0].destination_arn == "arn:aws:firehose:us-east-1:000000000000:deliverystream/urbanmove-test-dev-logs"
    error_message = "The subscription filter must point at the given Firehose."
  }
}

run "permissions_can_be_limited_with_conditions" {
  command = plan

  variables {
    policy_statements = [{
      actions    = ["s3:ListBucket"]
      resources  = ["arn:aws:s3:::lake"]
      conditions = [{ test = "StringLike", variable = "s3:prefix", values = ["raw/*"] }]
    }]
  }

  assert {
    condition     = one(data.aws_iam_policy_document.this[0].statement[1].condition).variable == "s3:prefix"
    error_message = "Conditions must reach the policy of the role."
  }
}

run "the_package_travels_with_the_function_or_comes_from_s3" {
  command = plan

  variables {
    package_s3 = { bucket = "packages", key = "service.jar" }
  }

  assert {
    condition     = aws_lambda_function.this.filename == null && aws_lambda_function.this.s3_bucket == "packages" && aws_lambda_function.this.s3_key == "service.jar"
    error_message = "With package_s3, the code must come from S3 only."
  }
}
