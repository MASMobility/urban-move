resource "aws_ssm_parameter" "secret" {
  for_each = nonsensitive(toset(keys(var.secrets)))

  name  = "${local.ssm_prefix}/${each.key}"
  type  = "SecureString"
  value = var.secrets[each.key]
}

resource "aws_ssm_parameter" "name_prefix" {
  name  = "${local.ssm_prefix}/name-prefix"
  type  = "String"
  value = local.name_prefix
}
