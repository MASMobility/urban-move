locals {
  name_prefix = "urbanmove-${var.owner}-${var.environment}"

  ssm_prefix = "/urbanmove/${var.owner}/${var.environment}"

  tags = {
    Project     = "urbanmove"
    Owner       = var.owner
    Environment = var.environment
    ManagedBy   = "terraform"
  }
}

data "aws_iam_role" "lab" {
  count = var.lab_role_name == null ? 0 : 1
  name  = var.lab_role_name
}

locals {
  execution_role_arn = var.lab_role_name == null ? null : data.aws_iam_role.lab[0].arn
}
