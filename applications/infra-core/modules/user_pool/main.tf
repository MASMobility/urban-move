resource "aws_cognito_user_pool" "user_pool" {
  name                     = var.name
  username_attributes      = ["email"]
  auto_verified_attributes = ["email"]
  mfa_configuration        = "ON"
  user_pool_tier           = "ESSENTIALS"
  tags                     = var.tags

  software_token_mfa_configuration {
    enabled = true
  }

  password_policy {
    minimum_length    = var.password_policy_minimum_length
    require_lowercase = var.password_policy_require_lowercase
    require_uppercase = var.password_policy_require_uppercase
    require_numbers   = var.password_policy_require_numbers
    require_symbols   = var.password_policy_require_symbols
  }
  username_configuration {
    case_sensitive = false
  }

  dynamic "lambda_config" {
    for_each = anytrue([var.post_confirmation_lambda_arn != null, var.pre_token_lambda_arn != null]) ? [1] : []

    content {
      post_confirmation = var.post_confirmation_lambda_arn

      dynamic "pre_token_generation_config" {
        for_each = var.pre_token_lambda_arn[*]

        content {
          lambda_arn     = pre_token_generation_config.value
          lambda_version = "V2_0"
        }
      }
    }
  }

  schema {
    name                = "notificationsEnabled"
    attribute_data_type = "Boolean"
    mutable             = true
  }

  schema {
    name                = "pushEndpoint"
    attribute_data_type = "String"
    mutable             = true

    string_attribute_constraints {
      min_length = 0
      max_length = 2048
    }
  }
}

resource "aws_cognito_user_group" "role" {
  for_each     = local.roles
  name         = each.key
  user_pool_id = aws_cognito_user_pool.user_pool.id
  description  = each.value
}

resource "aws_cognito_user_pool_client" "apps" {
  name                          = "${var.name}-apps"
  user_pool_id                  = aws_cognito_user_pool.user_pool.id
  generate_secret               = false
  explicit_auth_flows           = ["ALLOW_ADMIN_USER_PASSWORD_AUTH", "ALLOW_REFRESH_TOKEN_AUTH"]
  prevent_user_existence_errors = "ENABLED"
  write_attributes              = [local.unused_attribute]

  access_token_validity  = var.access_token_validity.value
  id_token_validity      = var.id_token_validity.value
  refresh_token_validity = var.refresh_token_validity.value

  token_validity_units {
    access_token  = var.access_token_validity.unit
    id_token      = var.id_token_validity.unit
    refresh_token = var.refresh_token_validity.unit
  }
}

resource "aws_cognito_user_pool_client" "sign_up" {
  name                          = "${var.name}-sign-up"
  user_pool_id                  = aws_cognito_user_pool.user_pool.id
  generate_secret               = false
  explicit_auth_flows           = ["ALLOW_REFRESH_TOKEN_AUTH"]
  prevent_user_existence_errors = "ENABLED"
  write_attributes              = ["email", "name", "phone_number"]
}
