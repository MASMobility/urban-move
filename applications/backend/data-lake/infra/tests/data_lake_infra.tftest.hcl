mock_provider "aws" {
  mock_data "aws_iam_policy_document" {
    defaults = {
      json = "{\"Version\":\"2012-10-17\",\"Statement\":[]}"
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

  mock_data "aws_ssm_parameter" {
    defaults = {
      insecure_value = "{\"name_prefix\":\"urbanmove-dev\",\"execution_role_arn\":null,\"event_bus_name\":\"bus\",\"event_bus_arn\":\"arn:aws:events:us-east-1:000000000000:event-bus/bus\",\"alarms_topic_arn\":\"arn:aws:sns:us-east-1:000000000000:alarms\",\"packages_bucket\":\"packages\",\"api_id\":\"abc123\",\"api_execution_arn\":\"arn:aws:execute-api:us-east-1:000000000000:abc123\",\"jwt_authorizer_id\":\"jwt1\",\"user_pool_id\":\"us-east-1_Test12345\",\"user_pool_arn\":\"arn:aws:cognito-idp:us-east-1:000000000000:userpool/us-east-1_Test12345\",\"user_pool_client_id\":\"client\",\"sign_up_client_id\":\"client2\"}"
    }
  }
}

variables {
  owner = "test"
}

run "the_three_steps_of_the_lake_are_deployed" {
  command = apply

  assert {
    condition     = toset(keys(module.functions.registered)) == toset(["ingest-events", "validate-events", "curate-events"])
    error_message = "The lake deploys its three steps and nothing else."
  }

  assert {
    condition     = one(aws_s3_bucket_notification.lake.queue).filter_prefix == "raw/events/"
    error_message = "Only new raw events may start validate: its own output must not."
  }

  assert {
    condition     = output.data_lake.database == "urbanmove_dev_lake"
    error_message = "The names must come from the prefix that infra-core shares."
  }
}
