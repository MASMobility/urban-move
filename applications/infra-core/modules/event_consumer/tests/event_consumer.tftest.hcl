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

run "rule_sends_the_consumed_events_to_the_queue" {
  command = plan

  assert {
    condition     = jsondecode(aws_cloudwatch_event_rule.this.event_pattern)["detail-type"] == ["UserRegistered"]
    error_message = "Pattern must match the consumed detail types."
  }

  assert {
    condition     = one(data.aws_iam_policy_document.queue.statement[0].principals).identifiers == toset(["events.amazonaws.com"])
    error_message = "Only EventBridge may send messages to the queue."
  }
}

run "needs_detail_types_or_pattern" {
  command = plan

  variables {
    detail_types = []
  }

  expect_failures = [aws_cloudwatch_event_rule.this]
}
