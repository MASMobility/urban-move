data "aws_region" "current" {}

locals {
  post_confirmation_lambda = "${local.name_prefix}-identity-on-confirmation:live"
  pre_token_lambda         = "${local.name_prefix}-identity-on-token:live"
  function_arn_prefix      = "arn:aws:lambda:${data.aws_region.current.name}:${data.aws_caller_identity.current.account_id}:function"
}

module "users" {
  source = "../modules/user_pool"

  name                         = "${local.name_prefix}-users"
  post_confirmation_lambda_arn = "${local.function_arn_prefix}:${local.post_confirmation_lambda}"
  pre_token_lambda_arn         = "${local.function_arn_prefix}:${local.pre_token_lambda}"
  tags                         = var.tags
}
