# dev environment: the root that wires every UrbanMove stack together.
# Each person deploys it in their own account/session when needed and
# destroys it afterwards (ADR-0002); state lives in their own bucket
# created by ../../bootstrap.

provider "aws" {
  region = var.region

  # AWS Emulator: endpoint comes from AWS_ENDPOINT_URL (https://127.0.0.1:9297, ADR-0008).
  skip_credentials_validation = var.target == "emulator"
  skip_requesting_account_id  = var.target == "emulator"
  s3_use_path_style           = var.target == "emulator"

  default_tags {
    tags = local.tags
  }
}

locals {
  # e.g. urbanmove-sergio-dev-<resource>
  name_prefix = "urbanmove-${var.owner}-${var.environment}"

  # Root of this deployment's SSM parameters, e.g. /urbanmove/sergio/dev
  ssm_prefix = "/urbanmove/${var.owner}/${var.environment}"

  tags = {
    Project     = "urbanmove"
    Owner       = var.owner
    Environment = var.environment
    ManagedBy   = "terraform"
  }
}

# Execution role shared by Lambdas, Pipes and Scheduler in AWS Academy (LabRole).
data "aws_iam_role" "lab" {
  count = var.lab_role_name == null ? 0 : 1
  name  = var.lab_role_name
}

locals {
  # null when modules must create their own roles (AWS Emulator / real AWS).
  execution_role_arn = var.lab_role_name == null ? null : data.aws_iam_role.lab[0].arn
}

# Stacks wired by later tasks. Every module receives name_prefix, tags,
# execution_role_arn and ssm_prefix from here.
#   TF-03 Cognito            module "cognito"
#   TF-05 EventBridge + SQS  module "bus"
#   TF-06 Service tables     module "tables" (only reservations, maintenance-orders, relocation-orders: ADR-0004)
#   TF-07 Data lake          module "lake" (raw/, trusted/, curated/; Kinesis + Firehose for telemetry)
#   Lambdas from backend/functions.json (status implemented)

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
