data "aws_region" "current" {}

locals {
  post_confirmation_lambda = "${local.name_prefix}-identity-on-confirmation:live"
}

module "users" {
  source = "../modules/user_pool"

  name                         = "${local.name_prefix}-users"
  post_confirmation_lambda_arn = "arn:aws:lambda:${data.aws_region.current.name}:${data.aws_caller_identity.current.account_id}:function:${local.post_confirmation_lambda}"
  tags                         = var.tags
}
