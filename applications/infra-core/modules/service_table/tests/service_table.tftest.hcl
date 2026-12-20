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
      arn = "arn:aws:glue:us-east-1:000000000000:database/urbanmove_test_dev_lake"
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
  context = {
    name_prefix        = "urbanmove-test-dev"
    execution_role_arn = null
    event_bus_arn      = "arn:aws:events:us-east-1:000000000000:event-bus/urbanmove-test-dev-bus"
    alarms_topic_arn   = "arn:aws:sns:us-east-1:000000000000:alarms"
  }
  service    = "reservations"
  hash_key   = "vehicleId"
  attributes = { vehicleId = "S", userId = "S" }
  indexes    = [{ name = "by-user", hash_key = "userId" }]
}

run "the_table_belongs_to_the_service_and_publishes_to_the_bus" {
  command = apply

  assert {
    condition     = output.name == "urbanmove-test-dev-reservations"
    error_message = "The table must be named after its service."
  }

  assert {
    condition     = output.pipe_arn != null
    error_message = "The events written in the table must reach the bus."
  }
}
