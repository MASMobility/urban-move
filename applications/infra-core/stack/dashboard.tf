module "dashboard" {
  source = "../modules/dashboard"
  count  = var.dashboard ? 1 : 0

  name           = "${local.name_prefix}-dashboard"
  schema         = file("${path.module}/../../../documents/contracts/dashboard.graphql")
  user_pool      = module.users
  api_endpoint   = module.api.endpoint
  event_bus_name = module.bus.name
  role_arn       = local.execution_role_arn
  alarm_actions  = [aws_sns_topic.alarms.arn]
  tags           = var.tags
}
