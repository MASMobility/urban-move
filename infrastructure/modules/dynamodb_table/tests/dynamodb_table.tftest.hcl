mock_provider "aws" {
  mock_data "aws_iam_policy_document" {
    defaults = {
      json = "{\"Version\":\"2012-10-17\",\"Statement\":[]}"
    }
  }
}

variables {
  name                     = "urbanmove-test-dev-reservations"
  hash_key                 = "vehicleId"
  attributes               = { vehicleId = "S", userId = "S" }
  global_secondary_indexes = [{ name = "by-user", hash_key = "userId" }]
}

run "on_demand_with_pitr_and_no_stream" {
  command = plan

  assert {
    condition     = aws_dynamodb_table.this.billing_mode == "PAY_PER_REQUEST" && aws_dynamodb_table.this.point_in_time_recovery[0].enabled
    error_message = "Table must be on-demand with PITR."
  }

  assert {
    condition     = aws_dynamodb_table.this.stream_enabled == false
    error_message = "Streams are off unless requested."
  }
}

run "stream_on_request" {
  command = plan

  variables {
    stream_view_type = "NEW_AND_OLD_IMAGES"
  }

  assert {
    condition     = aws_dynamodb_table.this.stream_enabled && aws_dynamodb_table.this.stream_view_type == "NEW_AND_OLD_IMAGES"
    error_message = "Stream must be enabled with the requested view."
  }
}

run "keys_must_be_declared" {
  command = plan

  variables {
    range_key = "createdAt"
  }

  expect_failures = [aws_dynamodb_table.this]
}
