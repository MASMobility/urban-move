resource "aws_ssm_parameter" "infra_core" {
  name = "${local.ssm_prefix}/infra-core"
  type = "String"

  insecure_value = jsonencode({
    name_prefix          = local.name_prefix
    execution_role_arn   = local.execution_role_arn
    event_bus_name       = module.bus.name
    event_bus_arn        = module.bus.arn
    alarms_topic_arn     = aws_sns_topic.alarms.arn
    packages_bucket      = aws_s3_bucket.packages.id
    api_id               = module.api.api_id
    device_authorizer_id = module.api.device_authorizer_id
  })
}
