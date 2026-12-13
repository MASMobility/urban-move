module "api" {
  source = "../../modules/http_api"

  name               = "${local.name_prefix}-api"
  tags               = local.tags
  log_retention_days = var.log_retention_days
  cors_allow_origins = var.cors_allow_origins
  throttling         = var.api_throttling

  jwt = null

  device_authorizer = null
}
