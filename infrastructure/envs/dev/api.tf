# TF-04: the single HTTP API. Routes come from http_lambda modules.
module "api" {
  source = "../../modules/http_api"

  name               = "${local.name_prefix}-api"
  tags               = local.tags
  log_retention_days = var.log_retention_days
  cors_allow_origins = var.cors_allow_origins
  throttling         = var.api_throttling

  # TODO(TF-03): set from module.cognito outputs (issuer, app client ids).
  jwt = null

  # Set when telemetry-authorize-device exists; it reads x-api-key (ADR-0007).
  device_authorizer = null
}
