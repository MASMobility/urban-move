locals {
  mart_builder_prefix = "build-"
  default_batch_size  = 10

  bus_consumers = {
    for name, f in local.own_functions : name => f
    if f.trigger.type == "sqs" && !startswith(name, local.mart_builder_prefix) && !can(f.trigger.route)
  }

  api_consumers = { for name, f in local.own_functions : name => f if can(f.trigger.route) }

  object_consumers = { for name, f in local.own_functions : name => f if f.trigger.type == "s3" }
  scheduled        = { for name, f in local.own_functions : name => f if f.trigger.type == "schedule" }
  invoked          = { for name, f in local.own_functions : name => f if f.trigger.type == "invoke" }

  attempts_per_asynchronous_call = 3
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

module "api_consumer" {
  source   = "../queue_consumer"
  for_each = local.api_consumers

  function                    = local.functions[each.key]
  queue_name                  = "${var.context.name_prefix}-${each.value.trigger.queue}"
  message_retention_days      = try(each.value.trigger.retentionDays, null)
  batch_size                  = try(each.value.trigger.batchSize, local.default_batch_size)
  max_batching_window_seconds = try(each.value.trigger.batchWindowSeconds, 0)
  maximum_concurrency         = try(each.value.trigger.maxConcurrency, null)
  role_arn                    = var.context.execution_role_arn
  log_retention_days          = var.log_retention_days
  alarm_actions               = [var.context.alarms_topic_arn]
  tags                        = var.tags
}

module "queue_route" {
  source   = "../queue_route"
  for_each = var.context.device_authorizer_id == null ? {} : local.api_consumers

  name          = "${var.context.name_prefix}-${each.value.trigger.queue}"
  api_id        = var.context.api_id
  route_key     = each.value.trigger.route
  authorizer_id = var.context.device_authorizer_id
  queue_url     = module.api_consumer[each.key].queue_url
  queue_arn     = module.api_consumer[each.key].queue_arn
  role_arn      = var.context.execution_role_arn
  tags          = var.tags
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
  network              = local.functions[each.key].network
  role_arn             = var.context.execution_role_arn
  log_retention_days   = var.log_retention_days
  tags                 = var.tags
}

resource "aws_cloudwatch_metric_alarm" "invoked_failing" {
  for_each = local.invoked

  alarm_name          = "${local.functions[each.key].name}-failing"
  alarm_description   = "${local.functions[each.key].name} failed ${local.attempts_per_asynchronous_call} times, all the attempts of an asynchronous call; read its logs."
  namespace           = "AWS/Lambda"
  metric_name         = "Errors"
  dimensions          = { FunctionName = module.invoked[each.key].function_name }
  statistic           = "Sum"
  period              = 1800
  evaluation_periods  = 1
  comparison_operator = "GreaterThanOrEqualToThreshold"
  threshold           = local.attempts_per_asynchronous_call
  treat_missing_data  = "notBreaching"
  alarm_actions       = [var.context.alarms_topic_arn]
  ok_actions          = [var.context.alarms_topic_arn]
  tags                = var.tags
}
