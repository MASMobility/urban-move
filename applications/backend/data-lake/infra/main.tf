locals {
  environment = "dev"

  tags = {
    Project     = "urbanmove"
    Owner       = var.owner
    Environment = local.environment
    ManagedBy   = "terraform"
    Component   = "data-lake"
  }
}

module "context" {
  source = "../../../infra-core/modules/shared_context"

  owner       = var.owner
  environment = local.environment
}

module "functions" {
  source = "../../../infra-core/modules/registry_functions"

  folder             = "data-lake"
  context            = module.context
  snap_start         = var.target == "aws"
  log_retention_days = 7
  data_lake          = module.lake
  tags               = local.tags

  settings = {
    curate-events = {
      CURATE_MIN_NEW_EVENTS  = "500"
      CURATE_MAX_AGE_MINUTES = "15"
    }
  }
}
