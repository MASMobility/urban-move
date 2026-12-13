locals {
  # Only implemented functions have a jar to deploy (backend/<service>/target/<service>.jar).
  functions = {
    for f in jsondecode(file("${path.module}/../../../backend/functions.json")).functions :
    f.name => f if f.status == "implemented"
  }

  # SQS consumers. Mart builders (data-platform-build-*) also need their mart
  # table, so they use modules/mart_builder and are wired with the marts (TF-10).
  sqs_consumers = {
    for name, f in local.functions : name => f
    if f.trigger.type == "sqs" && !startswith(name, "data-platform-build-")
  }

  # IAM actions for the `uses` access levels of functions.json.
  dynamodb_actions = {
    read      = ["dynamodb:GetItem", "dynamodb:Query", "dynamodb:BatchGetItem"]
    write     = ["dynamodb:PutItem", "dynamodb:UpdateItem", "dynamodb:DeleteItem", "dynamodb:ConditionCheckItem"]
    readwrite = ["dynamodb:GetItem", "dynamodb:Query", "dynamodb:BatchGetItem", "dynamodb:PutItem", "dynamodb:UpdateItem", "dynamodb:DeleteItem", "dynamodb:ConditionCheckItem"]
  }
}

# One queue + DLQ (+ alarm) per consumer, subscribed to the bus by detail-type.
module "consumer" {
  source   = "../../modules/event_consumer"
  for_each = local.sqs_consumers

  queue_name         = "${local.name_prefix}-${each.value.trigger.queue}"
  event_bus_name     = module.bus.name
  detail_types       = each.value.consumes
  role_arn           = local.execution_role_arn
  log_retention_days = var.log_retention_days
  alarm_actions      = [aws_sns_topic.alarms.arn]
  tags               = local.tags

  function = {
    name                 = "${local.name_prefix}-${each.key}"
    handler              = each.value.handler
    package_file         = "${path.module}/../../../backend/${each.value.service}/target/${each.value.service}.jar"
    memory_mb            = try(each.value.memoryMb, 512)
    timeout_seconds      = try(each.value.timeoutSeconds, 15)
    reserved_concurrency = try(each.value.reservedConcurrency, -1)
    environment = merge(
      { EVENT_BUS_NAME = module.bus.name },
      { for u in try(each.value.uses, []) : "TABLE_${upper(replace(u.name, "-", "_"))}" => module.table[u.name].name if u.kind == "dynamodb" && contains(keys(local.service_tables), u.name) }
    )
    # TODO(TF-07/TF-10): `uses` of marts, buckets and Athena once those resources exist.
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
