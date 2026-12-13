# The domain event bus (urbanmove-bus). Every service publishes here, either
# with PutEvents (stateless services) or through EventBridge Pipes from its
# table's stream (outbox, TF-06). Consumers subscribe with modules/event_consumer.
# The archive keeps every event for a while so a consumer can be replayed after
# a bug fix; the data lake (raw/) keeps the complete history.

resource "aws_cloudwatch_event_bus" "this" {
  name = var.name
  tags = var.tags
}

resource "aws_cloudwatch_event_archive" "this" {
  count = var.archive_retention_days > 0 ? 1 : 0

  name             = "${var.name}-archive"
  description      = "Every event of ${var.name}, for replay."
  event_source_arn = aws_cloudwatch_event_bus.this.arn
  retention_days   = var.archive_retention_days
}
