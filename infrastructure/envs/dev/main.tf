# dev environment: the root that wires every UrbanMove stack together.
# Each person deploys it in their own account/session when needed and
# destroys it afterwards (ADR-0002); state lives in their own bucket
# created by ../../bootstrap.

provider "aws" {
  region = var.region

  # LocalStack: endpoint comes from AWS_ENDPOINT_URL (http://localhost:4566).
  skip_credentials_validation = var.target == "localstack"
  skip_requesting_account_id  = var.target == "localstack"
  s3_use_path_style           = var.target == "localstack"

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
  # null when modules must create their own roles (LocalStack / real AWS).
  execution_role_arn = var.lab_role_name == null ? null : data.aws_iam_role.lab[0].arn
}

# Stacks wired by later tasks. Every module receives name_prefix, tags,
# execution_role_arn and ssm_prefix from here.
#   TF-03 Cognito            module "cognito"
#   TF-04 API Gateway        module "api"
#   TF-05 EventBridge + SQS  module "bus"
#   TF-06 Service tables     module "tables"
#   TF-07 Data lake          module "lake"
#   Lambdas from backend/functions.json (status implemented)
