module "function" {
  source = "../lambda_function"

  name                 = var.function.name
  handler              = var.function.handler
  package_file         = var.function.package_file
  runtime              = var.function.runtime
  memory_mb            = var.function.memory_mb
  timeout_seconds      = var.function.timeout_seconds
  reserved_concurrency = var.function.reserved_concurrency
  snap_start           = var.function.snap_start
  environment          = var.function.environment
  policy_statements    = var.function.policy_statements
  role_arn             = var.role_arn
  log_retention_days   = var.log_retention_days
  log_archive          = var.log_archive
  tags                 = var.tags
}

resource "aws_cloudwatch_event_rule" "this" {
  name                = var.function.name
  schedule_expression = var.schedule_expression
  state               = var.enabled ? "ENABLED" : "DISABLED"
  tags                = var.tags
}

resource "aws_cloudwatch_event_target" "this" {
  rule  = aws_cloudwatch_event_rule.this.name
  arn   = module.function.alias_arn
  input = var.input
}

resource "aws_lambda_permission" "events" {
  statement_id  = "AllowEventBridgeSchedule"
  action        = "lambda:InvokeFunction"
  function_name = module.function.function_name
  qualifier     = module.function.alias_name
  principal     = "events.amazonaws.com"
  source_arn    = aws_cloudwatch_event_rule.this.arn
}
