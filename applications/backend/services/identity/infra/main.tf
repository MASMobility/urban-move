locals {
  environment = "dev"

  tags = {
    Project     = "urbanmove"
    Owner       = var.owner
    Environment = local.environment
    ManagedBy   = "terraform"
    Component   = "identity"
  }
}

module "context" {
  source = "../../../../infra-core/modules/shared_context"

  environment = local.environment
}

module "functions" {
  source = "../../../../infra-core/modules/registry_functions"

  folder             = "services/identity"
  context            = module.context
  snap_start         = var.target == "aws"
  log_retention_days = 7
  settings           = { identity-on-confirmation = { ADMIN_EMAIL = var.admin_email } }
  tags               = local.tags
}
