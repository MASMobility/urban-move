module "users" {
  source = "../modules/user_pool"
  name   = "${local.name_prefix}-users"
  tags   = var.tags
}
