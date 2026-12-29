mock_provider "aws" {
  mock_data "aws_iam_policy_document" {
    defaults = {
      json = "{\"Version\":\"2012-10-17\",\"Statement\":[]}"
    }
  }
}

variables {
  function = {
    name         = "urbanmove-test-dev-reservations-expire"
    handler      = "com.urbanmove.reservations.ExpireReservationsHandler::handleRequest"
    package_file = "main.tf"
  }
  schedule_expression = "rate(1 minute)"
}

run "enabled_schedule" {
  command = plan

  assert {
    condition     = aws_cloudwatch_event_rule.this.schedule_expression == "rate(1 minute)" && aws_cloudwatch_event_rule.this.state == "ENABLED"
    error_message = "Schedule must be enabled with the given expression."
  }

  assert {
    condition     = aws_lambda_permission.events.qualifier == "live"
    error_message = "Invoke permission must be on the alias that the rule calls."
  }
}

run "can_be_disabled" {
  command = plan

  variables {
    enabled = false
  }

  assert {
    condition     = aws_cloudwatch_event_rule.this.state == "DISABLED"
    error_message = "enabled = false must disable the rule."
  }
}

run "rejects_bad_expression" {
  command = plan

  variables {
    schedule_expression = "every minute"
  }

  expect_failures = [var.schedule_expression]
}

run "alarm_when_a_run_fails_in_all_its_attempts" {
  command = plan

  variables {
    alarm_actions = ["arn:aws:sns:us-east-1:000000000000:alarms"]
  }

  assert {
    condition     = aws_cloudwatch_metric_alarm.failing.metric_name == "Errors" && aws_cloudwatch_metric_alarm.failing.threshold == 3
    error_message = "Alarm must fire after the first attempt and its two retries."
  }

  assert {
    condition     = aws_cloudwatch_metric_alarm.failing.dimensions["FunctionName"] == "urbanmove-test-dev-reservations-expire"
    error_message = "Alarm must watch this function."
  }
}
