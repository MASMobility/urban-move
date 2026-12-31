locals {
  environment = "dev"

  tags = {
    Project     = "urbanmove"
    Owner       = var.owner
    Environment = local.environment
    ManagedBy   = "terraform"
    Component   = "data-marts"
  }
}

module "context" {
  source = "../../../infra-core/modules/shared_context"

  environment = local.environment
}

data "aws_ssm_parameter" "data_lake" {
  name = "/urbanmove/${local.environment}/data-lake"
}

module "functions" {
  source = "../../../infra-core/modules/registry_functions"

  folder             = "data-marts"
  context            = module.context
  snap_start         = var.target == "aws"
  log_retention_days = 7
  data_lake          = jsondecode(data.aws_ssm_parameter.data_lake.insecure_value)
  tables             = module.dynamodb_table
  aurora             = module.aurora
  orders             = module.orders
  neptune            = merge(module.neptune, { network = module.network.for_functions })
  tags               = local.tags
}
