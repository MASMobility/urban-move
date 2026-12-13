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
#   TF-07 Data lake          module "lake" (raw/, trusted/, curated/; Kinesis + Firehose for telemetry)
#   Lambdas from backend/functions.json (status implemented)
