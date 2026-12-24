locals {
  dlq_retention_days    = 14
  seconds_per_day       = 86400
  outbox_detail_as_json = "<$.dynamodb.NewImage.outbox.M.detail.S>"

  filter = jsonencode({
    eventName = ["INSERT", "MODIFY"]
    dynamodb = {
      NewImage = {
        outbox = { M = { detailType = { S = [{ exists = true }] } } }
      }
    }
  })
}

resource "aws_sqs_queue" "dlq" {
  name                      = "${var.name}-dlq"
  message_retention_seconds = local.dlq_retention_days * local.seconds_per_day
  sqs_managed_sse_enabled   = true
  tags                      = var.tags
}

data "aws_iam_policy_document" "assume" {
  count = var.role_arn == null ? 1 : 0

  statement {
    actions = ["sts:AssumeRole"]

    principals {
      type        = "Service"
      identifiers = ["pipes.amazonaws.com"]
    }
  }
}

data "aws_iam_policy_document" "pipe" {
  count = var.role_arn == null ? 1 : 0

  statement {
    sid       = "ReadStream"
    actions   = ["dynamodb:DescribeStream", "dynamodb:GetRecords", "dynamodb:GetShardIterator", "dynamodb:ListStreams"]
    resources = [var.stream_arn]
  }

  statement {
    sid       = "PublishToBus"
    actions   = ["events:PutEvents"]
    resources = [var.event_bus_arn]
  }

  statement {
    sid       = "DeadLetter"
    actions   = ["sqs:SendMessage"]
    resources = [aws_sqs_queue.dlq.arn]
  }
}

resource "aws_iam_role" "this" {
  count = var.role_arn == null ? 1 : 0

  name               = var.name
  assume_role_policy = data.aws_iam_policy_document.assume[0].json
  tags               = var.tags
}

resource "aws_iam_role_policy" "this" {
  count = var.role_arn == null ? 1 : 0

  name   = "outbox"
  role   = aws_iam_role.this[0].id
  policy = data.aws_iam_policy_document.pipe[0].json
}

resource "aws_pipes_pipe" "this" {
  name     = var.name
  role_arn = var.role_arn != null ? var.role_arn : aws_iam_role.this[0].arn
  source   = var.stream_arn
  target   = var.event_bus_arn
  tags     = var.tags

  source_parameters {
    dynamodb_stream_parameters {
      starting_position                  = "TRIM_HORIZON"
      batch_size                         = var.batch_size
      maximum_retry_attempts             = var.maximum_retry_attempts
      maximum_record_age_in_seconds      = -1
      on_partial_batch_item_failure      = "AUTOMATIC_BISECT"
      maximum_batching_window_in_seconds = 0

      dead_letter_config {
        arn = aws_sqs_queue.dlq.arn
      }
    }

    filter_criteria {
      filter {
        pattern = local.filter
      }
    }
  }

  target_parameters {
    input_template = local.outbox_detail_as_json

    eventbridge_event_bus_parameters {
      source      = var.event_source
      detail_type = "$.dynamodb.NewImage.outbox.M.detailType.S"
    }
  }

  depends_on = [aws_iam_role_policy.this]
}

resource "aws_cloudwatch_metric_alarm" "dlq" {
  alarm_name          = "${aws_sqs_queue.dlq.name}-not-empty"
  alarm_description   = "Outbox events of ${var.name} could not be published; inspect ${aws_sqs_queue.dlq.name}."
  namespace           = "AWS/SQS"
  metric_name         = "ApproximateNumberOfMessagesVisible"
  dimensions          = { QueueName = aws_sqs_queue.dlq.name }
  statistic           = "Maximum"
  period              = 60
  evaluation_periods  = 1
  comparison_operator = "GreaterThanThreshold"
  threshold           = 0
  treat_missing_data  = "notBreaching"
  alarm_actions       = var.alarm_actions
  ok_actions          = var.alarm_actions
  tags                = var.tags
}
