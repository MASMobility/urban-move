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
      arn = "arn:aws:s3:::orders"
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
      arn = "arn:aws:glue:us-east-1:000000000000:database/urbanmove_dev_orders"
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
      insecure_value = "{\"bucket_name\":\"lake\",\"bucket_arn\":\"arn:aws:s3:::lake\",\"database_name\":\"urbanmove_dev_lake\",\"workgroup_name\":\"urbanmove-dev-lake\",\"workgroup_arn\":\"arn:aws:athena:us-east-1:000000000000:workgroup/urbanmove-dev-lake\",\"catalog_arns\":[\"arn:aws:glue:us-east-1:000000000000:catalog\"],\"default_database_arns\":[\"arn:aws:glue:us-east-1:000000000000:database/default\"],\"athena_results_prefix\":\"athena-results/\",\"api_id\":\"api\",\"device_authorizer_id\":\"device-key\",\"name_prefix\":\"urbanmove-dev\",\"execution_role_arn\":null,\"event_bus_name\":\"bus\",\"event_bus_arn\":\"arn:aws:events:us-east-1:000000000000:event-bus/bus\",\"alarms_topic_arn\":\"arn:aws:sns:us-east-1:000000000000:alarms\",\"packages_bucket\":\"packages\"}"
    }
  }

  mock_data "aws_region" {
    defaults = {
      name = "us-east-1"
    }
  }

  mock_data "aws_availability_zones" {
    defaults = {
      names = ["us-east-1a", "us-east-1b", "us-east-1c"]
    }
  }

  mock_resource "aws_rds_cluster" {
    defaults = {
      arn = "arn:aws:rds:us-east-1:000000000000:cluster:marts"
      master_user_secret = [{
        kms_key_id    = "key"
        secret_arn    = "arn:aws:secretsmanager:us-east-1:000000000000:secret:marts"
        secret_status = "active"
      }]
    }
  }

  mock_resource "aws_neptune_cluster" {
    defaults = {
      endpoint            = "rides.neptune.local"
      port                = 8182
      cluster_resource_id = "cluster-RIDES"
    }
  }
}

variables {
  owner = "test"
}

run "there_is_one_builder_per_mart" {
  command = apply

  assert {
    condition = toset(keys(module.functions.registered)) == toset([
      "build-fleet-mart", "build-bookings-mart", "build-demand-mart", "build-zones-mart",
      "build-rides-mart", "build-maintenance-mart", "build-relocation-mart",
    ])
    error_message = "Each mart has its own builder."
  }

  assert {
    condition     = output.neptune.endpoint == "rides.neptune.local:8182"
    error_message = "The builder of rides needs the address and the port of Neptune."
  }

  assert {
    condition     = output.orders.database == "urbanmove_dev_orders"
    error_message = "The orders have a database of their own, apart from the lake."
  }

  assert {
    condition     = output.neptune.data_arn == "arn:aws:neptune-db:us-east-1:000000000000:cluster-RIDES/*"
    error_message = "The permission on the graph must name this cluster only."
  }
}
