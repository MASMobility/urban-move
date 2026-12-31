resource "aws_ssm_parameter" "data_lake" {
  name           = "/urbanmove/${local.environment}/data-lake"
  type           = "String"
  insecure_value = jsonencode(module.lake)
  tags           = local.tags
}
