data "aws_caller_identity" "current" {}

data "aws_ssm_parameter" "infra_core" {
  name = "/urbanmove/${var.owner}/${var.environment}/infra-core"
}

locals {
  infra_core = jsondecode(data.aws_ssm_parameter.infra_core.insecure_value)
}
