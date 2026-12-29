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

data "aws_iam_policy_document" "queue" {
  statement {
    sid       = "AllowBucketNotifications"
    actions   = ["sqs:SendMessage"]
    resources = [module.consumer.queue_arn]

    principals {
      type        = "Service"
      identifiers = ["s3.amazonaws.com"]
    }

    condition {
      test     = "ArnEquals"
      variable = "aws:SourceArn"
      values   = [var.bucket_arn]
    }

    condition {
      test     = "StringEquals"
      variable = "aws:SourceAccount"
      values   = [var.bucket_account_id]
    }
  }
}

resource "aws_sqs_queue_policy" "this" {
  queue_url = module.consumer.queue_url
  policy    = data.aws_iam_policy_document.queue.json
}
