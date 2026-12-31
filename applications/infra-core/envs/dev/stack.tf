locals {
  environment = "dev"

  tags = {
    Project     = "urbanmove"
    Owner       = var.owner
    Environment = local.environment
    ManagedBy   = "terraform"
  }
}

module "urbanmove" {
  source = "../../stack"

  environment   = local.environment
  tags          = local.tags
  lab_role_name = var.lab_role_name
  secrets       = var.secrets
  alarm_email   = var.alarm_email

  log_retention_days         = 7
  bus_archive_retention_days = 7
  cors_allow_origins         = ["http://localhost:4321"]
  api_throttling             = { rate_limit = 50, burst_limit = 100 }
  dashboard                  = var.target == "aws"
}
