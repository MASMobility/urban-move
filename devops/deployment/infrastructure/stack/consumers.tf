locals {
  implemented_functions = {
    for f in jsondecode(file("${path.module}/../../../../services/backend/functions.json")).functions :
    f.name => f if f.status == "implemented"
  }

  mart_builder_prefix = "data-platform-build-"

  sqs_consumers = {
    for name, f in local.implemented_functions : name => f
    if f.trigger.type == "sqs" && !startswith(name, local.mart_builder_prefix)
  }

  dynamodb_actions = {
    read      = ["dynamodb:GetItem", "dynamodb:Query", "dynamodb:BatchGetItem"]
    write     = ["dynamodb:PutItem", "dynamodb:UpdateItem", "dynamodb:DeleteItem", "dynamodb:ConditionCheckItem"]
    readwrite = ["dynamodb:GetItem", "dynamodb:Query", "dynamodb:BatchGetItem", "dynamodb:PutItem", "dynamodb:UpdateItem", "dynamodb:DeleteItem", "dynamodb:ConditionCheckItem"]
  }
}

module "consumer" {
  source   = "../modules/event_consumer"
  for_each = local.sqs_consumers

  queue_name         = "${local.name_prefix}-${each.value.trigger.queue}"
  event_bus_name     = module.bus.name
  detail_types       = each.value.consumes
  role_arn           = local.execution_role_arn
  log_retention_days = var.log_retention_days
  alarm_actions      = [aws_sns_topic.alarms.arn]
  tags               = var.tags

  function = {
    name                 = "${local.name_prefix}-${each.key}"
    handler              = each.value.handler
    package_file         = "${path.module}/../../../../services/backend/${each.value.service}/target/${each.value.service}.jar"
    memory_mb            = try(each.value.memoryMb, 512)
    timeout_seconds      = try(each.value.timeoutSeconds, 15)
    reserved_concurrency = try(each.value.reservedConcurrency, -1)
    snap_start           = var.snap_start
    environment = merge(
      { EVENT_BUS_NAME = module.bus.name },
      { for u in try(each.value.uses, []) : "TABLE_${upper(replace(u.name, "-", "_"))}" => module.table[u.name].name if u.kind == "dynamodb" && contains(keys(local.service_tables), u.name) }
    )
    policy_statements = concat(
      length(try(each.value.publishes, [])) == 0 ? [] : [{
        actions   = ["events:PutEvents"]
        resources = [module.bus.arn]
      }],
      [for u in try(each.value.uses, []) : {
        actions   = local.dynamodb_actions[u.access]
        resources = [module.table[u.name].arn, module.table[u.name].index_arns]
      } if u.kind == "dynamodb" && contains(keys(local.service_tables), u.name)]
    )
  }
}
