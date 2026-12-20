locals {
  environment = "dev"

  tags = {
    Project     = "urbanmove"
    Owner       = var.owner
    Environment = local.environment
    ManagedBy   = "terraform"
    Component   = "reservations"
  }
}

module "context" {
  source = "../../../../infra-core/modules/shared_context"

  owner       = var.owner
  environment = local.environment
}

module "table" {
  source = "../../../../infra-core/modules/service_table"

  context    = module.context
  service    = "reservations"
  hash_key   = "vehicleId"
  attributes = { vehicleId = "S", userId = "S" }
  indexes    = [{ name = "by-user", hash_key = "userId" }]
  tags       = local.tags
}

module "functions" {
  source = "../../../../infra-core/modules/registry_functions"

  folder             = "services/reservations"
  context            = module.context
  snap_start         = var.target == "aws"
  log_retention_days = 7
  tables             = { reservations = module.table }
  tags               = local.tags
}
