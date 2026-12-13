# TF-06: the only three service tables (ADR-0004), keys from db/README.md.
# Each one publishes through its own outbox Pipe (stream -> bus).
locals {
  service_tables = {
    reservations = {
      hash_key   = "vehicleId"
      attributes = { vehicleId = "S", userId = "S" }
      indexes    = [{ name = "by-user", hash_key = "userId" }]
      ttl        = "ttl" # cleanup safety net only; Scheduler expires reservations (ADR-0005)
    }
    maintenance-orders = {
      hash_key   = "orderId" # order items and VEHICLE#<id> lock items
      attributes = { orderId = "S", status = "S" }
      indexes    = [{ name = "by-status", hash_key = "status" }] # sparse: lock items have no status
      ttl        = null
    }
    relocation-orders = {
      hash_key   = "orderId"
      attributes = { orderId = "S" }
      indexes    = []
      ttl        = null
    }
  }
}

module "table" {
  source   = "../../modules/dynamodb_table"
  for_each = local.service_tables

  name                     = "${local.name_prefix}-${each.key}"
  hash_key                 = each.value.hash_key
  attributes               = each.value.attributes
  global_secondary_indexes = each.value.indexes
  ttl_attribute            = each.value.ttl
  stream_view_type         = "NEW_IMAGE"
  tags                     = local.tags
}

module "outbox" {
  source   = "../../modules/outbox_pipe"
  for_each = local.service_tables

  name          = "${local.name_prefix}-${each.key}-outbox"
  stream_arn    = module.table[each.key].stream_arn
  event_bus_arn = module.bus.arn
  event_source  = "urbanmove.${each.key}"
  role_arn      = local.execution_role_arn
  alarm_actions = [aws_sns_topic.alarms.arn]
  tags          = local.tags
}
