mock_provider "aws" {}

variables {
  name = "urbanmove-test-dev-bus"
}

run "bus_with_archive" {
  command = plan

  assert {
    condition     = aws_cloudwatch_event_bus.this.name == "urbanmove-test-dev-bus"
    error_message = "Bus must take the given name."
  }

  assert {
    condition     = length(aws_cloudwatch_event_archive.this) == 1 && aws_cloudwatch_event_archive.this[0].retention_days == 7
    error_message = "Archive must exist with the default retention."
  }
}

run "archive_disabled" {
  command = plan

  variables {
    archive_retention_days = 0
  }

  assert {
    condition     = length(aws_cloudwatch_event_archive.this) == 0
    error_message = "Retention 0 must disable the archive."
  }
}

run "rejects_negative_retention" {
  command = plan

  variables {
    archive_retention_days = -1
  }

  expect_failures = [var.archive_retention_days]
}
