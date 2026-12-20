locals {
  name = "${var.context.name_prefix}-${var.service}"
}

module "table" {
  source = "../dynamodb_table"

  name                     = local.name
  hash_key                 = var.hash_key
  attributes               = var.attributes
  global_secondary_indexes = var.indexes
  ttl_attribute            = "ttl"
  stream_view_type         = "NEW_IMAGE"
  tags                     = var.tags
}

module "outbox" {
  source = "../outbox_pipe"

  name          = "${local.name}-outbox"
  stream_arn    = module.table.stream_arn
  event_bus_arn = var.context.event_bus_arn
  event_source  = "urbanmove.${var.service}"
  role_arn      = var.context.execution_role_arn
  alarm_actions = [var.context.alarms_topic_arn]
  tags          = var.tags
}
