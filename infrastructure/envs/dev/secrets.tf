# Secrets and shared configuration. Lambdas read them at runtime by name
# (never baked into code or environment variables in plain text).

resource "aws_ssm_parameter" "secret" {
  for_each = nonsensitive(toset(keys(var.secrets)))

  name  = "${local.ssm_prefix}/${each.key}"
  type  = "SecureString"
  value = var.secrets[each.key]
}

# Non-secret values other stacks and the frontend build can look up.
resource "aws_ssm_parameter" "name_prefix" {
  name  = "${local.ssm_prefix}/name-prefix"
  type  = "String"
  value = local.name_prefix
}
