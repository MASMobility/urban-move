module "table" {
  source = "../dynamodb_table"

  name                     = var.mart.name
  hash_key                 = var.mart.hash_key
  range_key                = var.mart.range_key
  attributes               = var.mart.attributes
  global_secondary_indexes = var.mart.global_secondary_indexes
  ttl_attribute            = var.mart.ttl_attribute
  point_in_time_recovery   = var.mart.point_in_time_recovery
  tags                     = var.tags
}

module "consumer" {
  source = "../event_consumer"

  queue_name                  = var.queue_name
  event_bus_name              = var.event_bus_name
  detail_types                = var.detail_types
  event_pattern               = var.event_pattern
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

  function = merge(var.function, {
    environment = merge(var.function.environment, { MART_TABLE = module.table.name })
    policy_statements = concat(var.function.policy_statements, [{
      actions   = ["dynamodb:GetItem", "dynamodb:PutItem", "dynamodb:UpdateItem", "dynamodb:DeleteItem", "dynamodb:BatchWriteItem"]
      resources = [module.table.arn]
    }])
  })
}
