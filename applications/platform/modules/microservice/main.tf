locals {
  mart_builder_prefix = "data-platform-build-"

  sqs_consumers = {
    for f in var.platform.functions : f.name => f
    if f.service == var.name && f.status == "implemented" && f.trigger.type == "sqs" && !startswith(f.name, local.mart_builder_prefix)
  }

  dynamodb_actions = {
    read      = ["dynamodb:GetItem", "dynamodb:Query", "dynamodb:BatchGetItem"]
    write     = ["dynamodb:PutItem", "dynamodb:UpdateItem", "dynamodb:DeleteItem", "dynamodb:ConditionCheckItem"]
    readwrite = ["dynamodb:GetItem", "dynamodb:Query", "dynamodb:BatchGetItem", "dynamodb:PutItem", "dynamodb:UpdateItem", "dynamodb:DeleteItem", "dynamodb:ConditionCheckItem"]
  }
}

module "table" {
  source = "../dynamodb_table"
  count  = var.table == null ? 0 : 1

  name                     = "${var.platform.name_prefix}-${var.name}"
  hash_key                 = var.table.hash_key
  range_key                = var.table.range_key
  attributes               = var.table.attributes
  global_secondary_indexes = var.table.indexes
  ttl_attribute            = "ttl"
  stream_view_type         = "NEW_IMAGE"
  tags                     = var.platform.tags
}

module "outbox" {
  source = "../outbox_pipe"
  count  = var.table == null ? 0 : 1

  name          = "${var.platform.name_prefix}-${var.name}-outbox"
  stream_arn    = module.table[0].stream_arn
  event_bus_arn = var.platform.event_bus_arn
  event_source  = "urbanmove.${var.name}"
  role_arn      = var.platform.role_arn
  alarm_actions = [var.platform.alarm_topic_arn]
  tags          = var.platform.tags
}

module "consumer" {
  source   = "../event_consumer"
  for_each = local.sqs_consumers

  queue_name         = "${var.platform.name_prefix}-${each.value.trigger.queue}"
  event_bus_name     = var.platform.event_bus_name
  detail_types       = each.value.consumes
  role_arn           = var.platform.role_arn
  log_retention_days = var.platform.log_retention_days
  alarm_actions      = [var.platform.alarm_topic_arn]
  tags               = var.platform.tags

  function = {
    name                 = "${var.platform.name_prefix}-${each.key}"
    handler              = each.value.handler
    package_file         = "${var.platform.artifacts_dir}/${var.name}/architecture/target/${var.name}.jar"
    memory_mb            = try(each.value.memoryMb, 512)
    timeout_seconds      = try(each.value.timeoutSeconds, 15)
    reserved_concurrency = try(each.value.reservedConcurrency, -1)
    snap_start           = var.platform.snap_start
    environment = merge(
      { EVENT_BUS_NAME = var.platform.event_bus_name },
      { for u in try(each.value.uses, []) : "TABLE_${upper(replace(u.name, "-", "_"))}" => module.table[0].name if u.kind == "dynamodb" && u.name == var.name && var.table != null }
    )
    policy_statements = concat(
      length(try(each.value.publishes, [])) == 0 ? [] : [{
        actions   = ["events:PutEvents"]
        resources = [var.platform.event_bus_arn]
      }],
      [for u in try(each.value.uses, []) : {
        actions   = local.dynamodb_actions[u.access]
        resources = flatten([module.table[0].arn, module.table[0].index_arns])
      } if u.kind == "dynamodb" && u.name == var.name && var.table != null]
    )
  }
}
