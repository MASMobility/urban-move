mock_provider "aws" {
  mock_data "aws_iam_policy_document" {
    defaults = {
      json = "{\"Version\":\"2012-10-17\",\"Statement\":[]}"
    }
  }
}

variables {
  function = {
    name            = "urbanmove-test-dev-validate-events"
    handler         = "com.urbanmove.datalake.validate.adapters.in.ValidateEventsHandler::handleRequest"
    package_file    = "main.tf"
    timeout_seconds = 20
  }
  queue_name = "urbanmove-test-dev-validate"
}

run "queue_and_dlq" {
  command = plan

  assert {
    condition     = aws_sqs_queue.dlq.name == "urbanmove-test-dev-validate-dlq"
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
    condition     = contains(aws_lambda_event_source_mapping.this.function_response_types, "ReportBatchItemFailures")
    error_message = "Partial batch failures must be enabled."
  }
}

run "large_batches" {
  command = plan

  variables {
    batch_size                  = 1000
    max_batching_window_seconds = 60
    maximum_concurrency         = 2
  }

  assert {
    condition     = aws_sqs_queue.this.visibility_timeout_seconds == 180
    error_message = "The wait to fill a batch must be added to the visibility timeout, or messages are delivered twice."
  }

  assert {
    condition = (
      aws_lambda_event_source_mapping.this.batch_size == 1000 &&
      aws_lambda_event_source_mapping.this.maximum_batching_window_in_seconds == 60 &&
      aws_lambda_event_source_mapping.this.scaling_config[0].maximum_concurrency == 2
    )
    error_message = "Batch settings must reach the event source mapping."
  }
}

run "dlq_alarm" {
  command = plan

  variables {
    alarm_actions = ["arn:aws:sns:us-east-1:000000000000:alarms"]
  }

  assert {
    condition     = aws_cloudwatch_metric_alarm.dlq.dimensions["QueueName"] == "urbanmove-test-dev-validate-dlq"
    error_message = "Alarm must watch the DLQ."
  }

  assert {
    condition     = aws_cloudwatch_metric_alarm.dlq.threshold == 0 && aws_cloudwatch_metric_alarm.dlq.comparison_operator == "GreaterThanThreshold"
    error_message = "Alarm must fire on the first message."
  }

  assert {
    condition     = aws_cloudwatch_metric_alarm.dlq.alarm_actions == toset(["arn:aws:sns:us-east-1:000000000000:alarms"])
    error_message = "Alarm must notify the given actions."
  }
}
