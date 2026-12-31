mock_provider "aws" {
  mock_resource "aws_cognito_user_pool" {
    defaults = {
      id = "us-east-1_Test12345"
    }
  }
}

variables {
  name = "urbanmove-dev-users"
}

run "every_account_needs_an_authenticator_app" {
  command = plan

  assert {
    condition     = aws_cognito_user_pool.user_pool.mfa_configuration == "ON"
    error_message = "MFA must be mandatory."
  }

  assert {
    condition     = aws_cognito_user_pool.user_pool.software_token_mfa_configuration[0].enabled
    error_message = "The second factor must be an authenticator app (TOTP)."
  }
}

run "profiles_keep_the_notification_data_and_can_change_it" {
  command = plan

  assert {
    condition     = tomap({ for s in aws_cognito_user_pool.user_pool.schema : s.name => s.attribute_data_type }) == tomap({ notificationsEnabled = "Boolean", pushEndpoint = "String" })
    error_message = "Attributes cannot be renamed or removed after the first deployment."
  }

  assert {
    condition     = alltrue([for s in aws_cognito_user_pool.user_pool.schema : s.mutable])
    error_message = "Users must be able to change their preference and their phone."
  }
}

run "there_is_one_group_per_role" {
  command = plan

  assert {
    condition     = toset(keys(aws_cognito_user_group.role)) == toset(["users", "staff", "admin"])
    error_message = "Groups must be users, staff and admin."
  }
}

run "access_is_short_and_the_session_lasts_a_month" {
  command = plan

  assert {
    condition     = aws_cognito_user_pool_client.apps.access_token_validity <= 15 && aws_cognito_user_pool_client.apps.token_validity_units[0].access_token == "minutes"
    error_message = "Access tokens must last at most 15 minutes."
  }

  assert {
    condition     = aws_cognito_user_pool_client.apps.id_token_validity <= 15 && aws_cognito_user_pool_client.apps.token_validity_units[0].id_token == "minutes"
    error_message = "ID tokens must last at most 15 minutes."
  }

  assert {
    condition     = aws_cognito_user_pool_client.apps.refresh_token_validity <= 30 && aws_cognito_user_pool_client.apps.token_validity_units[0].refresh_token == "days"
    error_message = "Refresh tokens must last at most 30 days."
  }
}

run "the_api_accepts_only_tokens_of_this_client" {
  command = apply

  assert {
    condition     = output.client_id == aws_cognito_user_pool_client.apps.id
    error_message = "client_id must be the id of the app client."
  }

  assert {
    condition     = output.jwt.audience[0] == aws_cognito_user_pool_client.apps.id
    error_message = "The API must accept only tokens of the app client."
  }
}

run "a_confirmed_account_calls_the_lambda_it_is_given" {
  command = plan

  variables {
    post_confirmation_lambda_arn = "arn:aws:lambda:us-east-1:000000000000:function:urbanmove-dev-identity-on-confirmation:live"
  }

  assert {
    condition     = aws_cognito_user_pool.user_pool.lambda_config[0].post_confirmation == var.post_confirmation_lambda_arn
    error_message = "Without the trigger, new accounts have no role."
  }
}
