# Event consumer: EventBridge rule -> SQS queue (+ DLQ) -> Lambda.
# A queue in front of every consumer (AGENTS.md): the producer never notices a
# failing consumer and nothing is lost. Delivery is at least once, so the
# handler must be idempotent; it reports partial batch failures so only the
# failed messages are retried.

locals {
  pattern = var.event_pattern != null ? var.event_pattern : jsonencode({
    "detail-type" = var.detail_types
  })
}

resource "aws_sqs_queue" "dlq" {
  name                      = "${var.queue_name}-dlq"
  message_retention_seconds = var.dlq_retention_seconds
  sqs_managed_sse_enabled   = true
  tags                      = var.tags
}

resource "aws_sqs_queue" "this" {
  name                       = var.queue_name
  message_retention_seconds  = var.message_retention_seconds
  visibility_timeout_seconds = var.function.timeout_seconds * 6 # AWS guidance for Lambda consumers
  sqs_managed_sse_enabled    = true
  tags                       = var.tags

  redrive_policy = jsonencode({
    deadLetterTargetArn = aws_sqs_queue.dlq.arn
    maxReceiveCount     = var.max_receive_count
  })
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
  arn            = aws_sqs_queue.this.arn
}

data "aws_iam_policy_document" "queue" {
  statement {
    sid       = "AllowEventBridgeRule"
    actions   = ["sqs:SendMessage"]
    resources = [aws_sqs_queue.this.arn]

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
  queue_url = aws_sqs_queue.this.id
  policy    = data.aws_iam_policy_document.queue.json
}

module "function" {
  source = "../lambda_function"

  name                 = var.function.name
  handler              = var.function.handler
  package_file         = var.function.package_file
  runtime              = var.function.runtime
  memory_mb            = var.function.memory_mb
  timeout_seconds      = var.function.timeout_seconds
  reserved_concurrency = var.function.reserved_concurrency
  snap_start           = var.function.snap_start
  environment          = var.function.environment
  role_arn             = var.role_arn
  log_retention_days   = var.log_retention_days
  tags                 = var.tags

  policy_statements = concat(var.function.policy_statements, [{
    actions   = ["sqs:ReceiveMessage", "sqs:DeleteMessage", "sqs:GetQueueAttributes", "sqs:ChangeMessageVisibility"]
    resources = [aws_sqs_queue.this.arn]
  }])
}

resource "aws_lambda_event_source_mapping" "this" {
  event_source_arn                   = aws_sqs_queue.this.arn
  function_name                      = module.function.function_arn
  batch_size                         = var.batch_size
  maximum_batching_window_in_seconds = var.max_batching_window_seconds
  function_response_types            = ["ReportBatchItemFailures"]

  dynamic "scaling_config" {
    for_each = var.maximum_concurrency == null ? [] : [1]

    content {
      maximum_concurrency = var.maximum_concurrency
    }
  }
}

# A message in the DLQ is an event this consumer gave up on: alarm on the first
# one so it is inspected and replayed, never silently lost.
resource "aws_cloudwatch_metric_alarm" "dlq" {
  alarm_name          = "${aws_sqs_queue.dlq.name}-not-empty"
  alarm_description   = "Events failed ${var.max_receive_count} times in ${var.queue_name}; inspect and replay ${aws_sqs_queue.dlq.name}."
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
