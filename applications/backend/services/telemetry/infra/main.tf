locals {
  environment = "dev"

  tags = {
    Project     = "urbanmove"
    Owner       = var.owner
    Environment = local.environment
    ManagedBy   = "terraform"
    Component   = "telemetry"
  }
}

module "context" {
  source = "../../../../infra-core/modules/shared_context"

  environment = local.environment
}

module "functions" {
  source = "../../../../infra-core/modules/registry_functions"

  folder             = "services/telemetry"
  context            = module.context
  snap_start         = var.target == "aws"
  log_retention_days = 7
  tags               = local.tags

  settings = {
    telemetry-report-readings = { LOW_BATTERY_PCT = "20" }
  }
}
