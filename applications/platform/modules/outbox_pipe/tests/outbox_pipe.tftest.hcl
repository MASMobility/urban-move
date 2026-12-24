mock_provider "aws" {
  mock_data "aws_iam_policy_document" {
    defaults = {
      json = "{\"Version\":\"2012-10-17\",\"Statement\":[]}"
    }
  }

  mock_resource "aws_iam_role" {
    defaults = {
      arn = "arn:aws:iam::000000000000:role/urbanmove-test-dev-reservations-outbox"
    }
  }
}

variables {
  name          = "urbanmove-test-dev-reservations-outbox"
  stream_arn    = "arn:aws:dynamodb:us-east-1:000000000000:table/urbanmove-test-dev-reservations/stream/2026-01-01T00:00:00.000"
  event_bus_arn = "arn:aws:events:us-east-1:000000000000:event-bus/urbanmove-test-dev-bus"
  event_source  = "urbanmove.reservations"
}

run "forwards_only_outbox_records" {
  command = plan

  assert {
    condition     = jsondecode(local.filter).eventName == ["INSERT", "MODIFY"]
    error_message = "Only inserts and updates may publish (not TTL deletes)."
  }

  assert {
    condition     = can(jsondecode(local.filter).dynamodb.NewImage.outbox.M.detailType)
    error_message = "Filter must require an outbox detailType."
  }

  assert {
    condition     = aws_pipes_pipe.this.target_parameters[0].eventbridge_event_bus_parameters[0].detail_type == "$.dynamodb.NewImage.outbox.M.detailType.S"
    error_message = "detail-type must come from the outbox."
  }

  assert {
    condition     = aws_pipes_pipe.this.target_parameters[0].eventbridge_event_bus_parameters[0].source == "urbanmove.reservations"
    error_message = "Source must be the owning service."
  }
}

run "dlq_and_alarm" {
  command = plan

  assert {
    condition     = aws_sqs_queue.dlq.name == "urbanmove-test-dev-reservations-outbox-dlq" && aws_sqs_queue.dlq.sqs_managed_sse_enabled
    error_message = "DLQ must be <name>-dlq and encrypted."
  }

  assert {
    condition     = aws_cloudwatch_metric_alarm.dlq.dimensions["QueueName"] == "urbanmove-test-dev-reservations-outbox-dlq"
    error_message = "Alarm must watch the DLQ."
  }
}

run "creates_role_without_lab_role" {
  command = plan

  assert {
    condition     = length(aws_iam_role.this) == 1
    error_message = "Without role_arn the module must create a role."
  }
}

run "uses_lab_role" {
  command = plan

  variables {
    role_arn = "arn:aws:iam::000000000000:role/LabRole"
  }

  assert {
    condition     = length(aws_iam_role.this) == 0 && aws_pipes_pipe.this.role_arn == "arn:aws:iam::000000000000:role/LabRole"
    error_message = "With role_arn no role is created and the Pipe uses it."
  }
}
