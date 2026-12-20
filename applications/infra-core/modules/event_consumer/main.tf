locals {
  pattern = var.event_pattern != null ? var.event_pattern : jsonencode({
    "detail-type" = var.detail_types
  })
}

module "consumer" {
  source = "../queue_consumer"

  function                    = var.function
  queue_name                  = var.queue_name
  batch_size                  = var.batch_size
  max_batching_window_seconds = var.max_batching_window_seconds
  max_receive_count           = var.max_receive_count
  message_retention_days      = var.message_retention_days
  dlq_retention_days          = var.dlq_retention_days
  maximum_concurrency         = var.maximum_concurrency
  alarm_actions               = var.alarm_actions
  role_arn                    = var.role_arn
  log_retention_days          = var.log_retention_days
  log_archive                 = var.log_archive
  tags                        = var.tags
}

resource "aws_cloudwatch_event_rule" "this" {
  name           = var.queue_name
  event_bus_name = var.event_bus_name
  event_pattern  = local.pattern
  tags           = var.tags

  lifecycle {
    precondition {
      condition     = var.event_pattern != null || length(var.detail_types) > 0
      error_message = "Set detail_types or event_pattern."
    }
  }
}

resource "aws_cloudwatch_event_target" "this" {
  rule           = aws_cloudwatch_event_rule.this.name
  event_bus_name = var.event_bus_name
  arn            = module.consumer.queue_arn
}

data "aws_iam_policy_document" "queue" {
  statement {
    sid       = "AllowEventBridgeRule"
    actions   = ["sqs:SendMessage"]
    resources = [module.consumer.queue_arn]

    principals {
      type        = "Service"
      identifiers = ["events.amazonaws.com"]
    }

    condition {
      test     = "ArnEquals"
      variable = "aws:SourceArn"
      values   = [aws_cloudwatch_event_rule.this.arn]
    }
  }
}

resource "aws_sqs_queue_policy" "this" {
  queue_url = module.consumer.queue_url
  policy    = data.aws_iam_policy_document.queue.json
}
