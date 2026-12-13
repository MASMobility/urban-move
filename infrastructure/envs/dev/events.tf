# TF-05: the domain event bus, with an archive for replay.
module "bus" {
  source = "../../modules/event_bus"

  name                   = "${local.name_prefix}-bus"
  archive_retention_days = var.bus_archive_retention_days
  tags                   = local.tags
}

# Operational alarms (one per consumer DLQ) notify this topic.
resource "aws_sns_topic" "alarms" {
  name              = "${local.name_prefix}-alarms"
  kms_master_key_id = "alias/aws/sns"
}

resource "aws_sns_topic_subscription" "alarms_email" {
  count = var.alarm_email == null ? 0 : 1

  topic_arn = aws_sns_topic.alarms.arn
  protocol  = "email"
  endpoint  = var.alarm_email
}
