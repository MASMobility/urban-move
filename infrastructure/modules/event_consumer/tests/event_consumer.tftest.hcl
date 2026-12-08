mock_provider "aws" {
  mock_data "aws_iam_policy_document" {
    defaults = {
      json = "{\"Version\":\"2012-10-17\",\"Statement\":[]}"
    }
  }
}

variables {
  function = {
    name            = "urbanmove-test-dev-profiles-on-user-registered"
    handler         = "com.urbanmove.profiles.CreateProfileOnRegistrationHandler::handleRequest"
    package_file    = "main.tf"
    timeout_seconds = 20
  }
  queue_name     = "urbanmove-test-dev-profiles-events"
  event_bus_name = "urbanmove-test-dev-bus"
  detail_types   = ["UserRegistered"]
}

run "queue_dlq_rule_and_mapping" {
  command = plan

  assert {
    condition     = aws_sqs_queue.dlq.name == "urbanmove-test-dev-profiles-events-dlq"
    error_message = "DLQ must be named <queue>-dlq."
  }

  assert {
    condition     = aws_sqs_queue.this.visibility_timeout_seconds == 120
    error_message = "Visibility timeout must be 6x the function timeout."
  }

  assert {
    condition     = aws_sqs_queue.this.sqs_managed_sse_enabled && aws_sqs_queue.dlq.sqs_managed_sse_enabled
    error_message = "Both queues must be encrypted at rest."
  }

  assert {
    condition     = jsondecode(aws_cloudwatch_event_rule.this.event_pattern)["detail-type"] == ["UserRegistered"]
    error_message = "Pattern must match the consumed detail types."
  }

  assert {
    condition     = contains(aws_lambda_event_source_mapping.this.function_response_types, "ReportBatchItemFailures")
    error_message = "Partial batch failures must be enabled."
  }
}

run "needs_detail_types_or_pattern" {
  command = plan

  variables {
    detail_types = []
  }

  expect_failures = [aws_cloudwatch_event_rule.this]
}
