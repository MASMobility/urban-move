locals {
  name_prefix = "urbanmove-${var.environment}"

  ssm_prefix = "/urbanmove/${var.environment}"
}

data "aws_iam_role" "lab" {
  count = var.lab_role_name == null ? 0 : 1
  name  = var.lab_role_name
}

locals {
  execution_role_arn = var.lab_role_name == null ? null : data.aws_iam_role.lab[0].arn
}
