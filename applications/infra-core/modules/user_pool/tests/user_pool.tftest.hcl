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
    error_message = "Profiles must be able to change the preference and the phone."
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

run "people_cannot_change_their_data_with_their_token" {
  command = plan

  assert {
    condition     = aws_cognito_user_pool_client.apps.write_attributes == toset(["nickname"])
    error_message = "The client that gives the tokens must not write any attribute that UrbanMove reads; only Profiles changes them."
  }
}

run "the_client_of_the_sign_up_never_gives_tokens" {
  command = plan

  assert {
    condition     = aws_cognito_user_pool_client.sign_up.write_attributes == toset(["email", "name", "phone_number"])
    error_message = "A new account brings its email, name and phone, and nothing else."
  }

  assert {
    condition     = aws_cognito_user_pool_client.sign_up.explicit_auth_flows == toset(["ALLOW_REFRESH_TOKEN_AUTH"])
    error_message = "Nobody may log in with the client of the sign-up: its tokens could change the email."
  }
}

run "every_token_goes_through_the_lambda_it_is_given" {
  command = plan

  variables {
    pre_token_lambda_arn = "arn:aws:lambda:us-east-1:000000000000:function:urbanmove-dev-identity-on-token:live"
  }

  assert {
    condition     = aws_cognito_user_pool.user_pool.lambda_config[0].pre_token_generation_config[0].lambda_arn == var.pre_token_lambda_arn
    error_message = "Without the trigger, a token also works directly in Cognito."
  }

  assert {
    condition     = aws_cognito_user_pool.user_pool.lambda_config[0].pre_token_generation_config[0].lambda_version == "V2_0" && aws_cognito_user_pool.user_pool.user_pool_tier == "ESSENTIALS"
    error_message = "Only version 2 of the event, which needs the Essentials plan, can change the access token."
  }
}
