mock_provider "aws" {
  mock_data "aws_iam_policy_document" {
    defaults = {
      json = "{\"Version\":\"2012-10-17\",\"Statement\":[]}"
    }
  }

  mock_resource "aws_cognito_user_pool" {
    defaults = {
      id = "us-east-1_Test12345"
    }
  }

  mock_resource "aws_appsync_graphql_api" {
    defaults = {
      arn  = "arn:aws:appsync:us-east-1:000000000000:apis/api1"
      uris = { GRAPHQL = "https://endpoint1.appsync-api.us-east-1.amazonaws.com/graphql" }
    }
  }

  mock_data "aws_region" {
    defaults = {
      name = "us-east-1"
    }
  }

  mock_data "aws_caller_identity" {
    defaults = {
      account_id = "000000000000"
    }
  }

  mock_resource "aws_s3_bucket" {
    defaults = {
      arn = "arn:aws:s3:::lake"
    }
  }

  mock_resource "aws_cloudwatch_log_group" {
    defaults = {
      arn = "arn:aws:logs:us-east-1:000000000000:log-group:test"
    }
  }

  mock_resource "aws_cloudwatch_event_rule" {
    defaults = {
      arn = "arn:aws:events:us-east-1:000000000000:rule/test"
    }
  }

  mock_resource "aws_sns_topic" {
    defaults = {
      arn = "arn:aws:sns:us-east-1:000000000000:alarms"
    }
  }

  mock_resource "aws_sqs_queue" {
    defaults = {
      arn = "arn:aws:sqs:us-east-1:000000000000:queue"
    }
  }

  mock_resource "aws_glue_catalog_database" {
    defaults = {
      arn = "arn:aws:glue:us-east-1:000000000000:database/urbanmove_dev_lake"
    }
  }

  mock_resource "aws_iam_role" {
    defaults = {
      arn = "arn:aws:iam::000000000000:role/test"
    }
  }

  mock_resource "aws_lambda_alias" {
    defaults = {
      arn = "arn:aws:lambda:us-east-1:000000000000:function:test:live"
    }
  }

  mock_resource "aws_cloudwatch_event_bus" {
    defaults = {
      arn = "arn:aws:events:us-east-1:000000000000:event-bus/test"
    }
  }

  mock_resource "aws_dynamodb_table" {
    defaults = {
      arn        = "arn:aws:dynamodb:us-east-1:000000000000:table/test"
      stream_arn = "arn:aws:dynamodb:us-east-1:000000000000:table/test/stream/1"
    }
  }
}

variables {
  environment                = "dev"
  tags                       = {}
  lab_role_name              = null
  log_retention_days         = 7
  secrets                    = {}
  cors_allow_origins         = ["http://localhost:4321"]
  api_throttling             = { rate_limit = 50, burst_limit = 100 }
  bus_archive_retention_days = 7
  alarm_email                = null
  dashboard                  = true
}

run "every_component_finds_what_infra_core_shares" {
  command = apply

  assert {
    condition     = aws_ssm_parameter.infra_core.name == "/urbanmove/dev/infra-core"
    error_message = "modules/shared_context looks for this name."
  }

  assert {
    condition = alltrue([
      for name in regexall("local\\.infra_core\\.([a-z_]+)", file("../modules/shared_context/outputs.tf"))[*][0] :
      contains(keys(jsondecode(aws_ssm_parameter.infra_core.insecure_value)), name)
    ])
    error_message = "Everything that modules/shared_context reads must be in the parameter."
  }
}

run "the_api_checks_the_tokens_of_cognito" {
  command = apply

  assert {
    condition     = module.api.jwt_authorizer_id != null
    error_message = "Without the authorizer, the routes that need a token cannot be created."
  }
}

run "the_dashboard_can_be_left_out" {
  command = apply

  variables {
    dashboard = false
  }

  assert {
    condition     = output.dashboard_graphql_url == null
    error_message = "AWS Emulator deploys everything except the dashboard."
  }
}

run "a_confirmed_account_starts_the_lambda_of_identity" {
  command = apply

  assert {
    condition     = endswith(local.post_confirmation_lambda, "-${[for f in jsondecode(file("../../backend/functions.json")).functions : f.name if try(f.trigger.event, "") == "PostConfirmation"][0]}:live")
    error_message = "The user pool must call the Lambda that functions.json registers for PostConfirmation."
  }
}
