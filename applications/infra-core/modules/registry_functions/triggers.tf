locals {
  mart_builder_prefix = "build-"
  default_batch_size  = 10

  bus_consumers = {
    for name, f in local.own_functions : name => f
    if f.trigger.type == "sqs" && !startswith(name, local.mart_builder_prefix)
  }

  object_consumers   = { for name, f in local.own_functions : name => f if f.trigger.type == "s3" }
  scheduled          = { for name, f in local.own_functions : name => f if f.trigger.type == "schedule" }
  routes             = { for name, f in local.own_functions : name => f if f.trigger.type == "http" }
  user_pool_triggers = { for name, f in local.own_functions : name => f if f.trigger.type == "cognito" }
  invoked            = { for name, f in local.own_functions : name => f if f.trigger.type == "invoke" }
}

module "bus_consumer" {
  source   = "../event_consumer"
  for_each = local.bus_consumers

  function                    = local.functions[each.key]
  queue_name                  = "${var.context.name_prefix}-${each.value.trigger.queue}"
  event_bus_name              = var.context.event_bus_name
  detail_types                = each.value.consumes
  batch_size                  = try(each.value.trigger.batchSize, local.default_batch_size)
  max_batching_window_seconds = try(each.value.trigger.batchWindowSeconds, 0)
  maximum_concurrency         = try(each.value.trigger.maxConcurrency, null)
  role_arn                    = var.context.execution_role_arn
  log_retention_days          = var.log_retention_days
  alarm_actions               = [var.context.alarms_topic_arn]
  tags                        = var.tags
}

module "object_consumer" {
  source   = "../object_consumer"
  for_each = local.object_consumers

  function                    = local.functions[each.key]
  queue_name                  = "${var.context.name_prefix}-${each.key}"
  bucket_arn                  = local.buckets[each.value.trigger.bucket].arn
  bucket_account_id           = var.context.account_id
  batch_size                  = try(each.value.trigger.batchSize, local.default_batch_size)
  max_batching_window_seconds = try(each.value.trigger.batchWindowSeconds, 0)
  maximum_concurrency         = try(each.value.trigger.maxConcurrency, null)
  role_arn                    = var.context.execution_role_arn
  log_retention_days          = var.log_retention_days
  alarm_actions               = [var.context.alarms_topic_arn]
  tags                        = var.tags
}

module "scheduled" {
  source   = "../scheduled_lambda"
  for_each = local.scheduled

  function            = local.functions[each.key]
  schedule_expression = each.value.trigger.expression
  role_arn            = var.context.execution_role_arn
  log_retention_days  = var.log_retention_days
  alarm_actions       = [var.context.alarms_topic_arn]
  tags                = var.tags
}

module "route" {
  source   = "../http_lambda"
  for_each = local.routes

  function           = local.functions[each.key]
  api_id             = var.context.api_id
  api_execution_arn  = var.context.api_execution_arn
  route_key          = "${each.value.trigger.method} ${each.value.trigger.path}"
  authorization_type = local.route_access[each.key].authorization_type
  authorizer_id      = local.route_access[each.key].authorizer_id
  allowed_roles      = local.route_access[each.key].allowed_roles
  role_arn           = var.context.execution_role_arn
  log_retention_days = var.log_retention_days
  tags               = var.tags
}

module "user_pool_trigger" {
  source   = "../lambda_function"
  for_each = local.user_pool_triggers

  name                 = local.functions[each.key].name
  handler              = local.functions[each.key].handler
  package_file         = local.functions[each.key].package_file
  package_s3           = local.functions[each.key].package_s3
  memory_mb            = local.functions[each.key].memory_mb
  timeout_seconds      = local.functions[each.key].timeout_seconds
  reserved_concurrency = local.functions[each.key].reserved_concurrency
  snap_start           = local.functions[each.key].snap_start
  environment          = local.functions[each.key].environment
  policy_statements    = local.functions[each.key].policy_statements
  role_arn             = var.context.execution_role_arn
  log_retention_days   = var.log_retention_days
  tags                 = var.tags
}

resource "aws_lambda_permission" "user_pool" {
  for_each = local.user_pool_triggers

  statement_id  = "AllowCognitoInvoke"
  action        = "lambda:InvokeFunction"
  function_name = module.user_pool_trigger[each.key].function_name
  qualifier     = module.user_pool_trigger[each.key].alias_name
  principal     = "cognito-idp.amazonaws.com"
  source_arn    = var.context.user_pool_arn
}

module "invoked" {
  source   = "../lambda_function"
  for_each = local.invoked

  name                 = local.functions[each.key].name
  handler              = local.functions[each.key].handler
  package_file         = local.functions[each.key].package_file
  package_s3           = local.functions[each.key].package_s3
  memory_mb            = local.functions[each.key].memory_mb
  timeout_seconds      = local.functions[each.key].timeout_seconds
  reserved_concurrency = local.functions[each.key].reserved_concurrency
  snap_start           = local.functions[each.key].snap_start
  environment          = local.functions[each.key].environment
  policy_statements    = local.functions[each.key].policy_statements
  role_arn             = var.context.execution_role_arn
  log_retention_days   = var.log_retention_days
  tags                 = var.tags
}
