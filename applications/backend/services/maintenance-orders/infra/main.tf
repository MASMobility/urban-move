locals {
  environment = "dev"

  tags = {
    Project     = "urbanmove"
    Owner       = var.owner
    Environment = local.environment
    ManagedBy   = "terraform"
    Component   = "maintenance-orders"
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
  service    = "maintenance-orders"
  hash_key   = "orderId"
  attributes = { orderId = "S", status = "S" }
  indexes    = [{ name = "by-status", hash_key = "status" }]
  tags       = local.tags
}

module "functions" {
  source = "../../../../infra-core/modules/registry_functions"

  folder             = "services/maintenance-orders"
  context            = module.context
  snap_start         = var.target == "aws"
  log_retention_days = 7
  tables             = { maintenance-orders = module.table }
  tags               = local.tags
}
