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
}

variables {
  folder             = "data-lake"
  snap_start         = true
  log_retention_days = 7
  context = {
    account_id         = "000000000000"
    name_prefix        = "urbanmove-dev"
    execution_role_arn = null
    event_bus_name     = "urbanmove-dev-bus"
    event_bus_arn      = "arn:aws:events:us-east-1:000000000000:event-bus/urbanmove-dev-bus"
    alarms_topic_arn   = "arn:aws:sns:us-east-1:000000000000:alarms"
    packages_bucket    = "packages"
  }
  data_lake = {
    bucket_name           = "lake"
    bucket_arn            = "arn:aws:s3:::lake"
    database_name         = "urbanmove_dev_lake"
    workgroup_name        = "urbanmove-dev-lake"
    workgroup_arn         = "arn:aws:athena:us-east-1:000000000000:workgroup/urbanmove-dev-lake"
    catalog_arns          = ["arn:aws:glue:us-east-1:000000000000:catalog"]
    default_database_arns = ["arn:aws:glue:us-east-1:000000000000:database/default"]
    athena_results_prefix = "athena-results/"
  }
  settings = {
    curate-events = { CURATE_MIN_NEW_EVENTS = "500", CURATE_MAX_AGE_MINUTES = "15" }
  }
}

run "each_trigger_of_the_registry_is_wired" {
  command = apply

  assert {
    condition = (
      contains(keys(module.bus_consumer), "ingest-events") &&
      contains(keys(module.object_consumer), "validate-events") &&
      contains(keys(module.scheduled), "curate-events")
    )
    error_message = "Ingest reads the bus, validate reads new files and curate runs on a schedule."
  }
}

run "only_the_functions_of_the_folder_are_deployed" {
  command = plan

  variables {
    folder    = "services/reservations"
    data_lake = null
    settings  = {}
  }

  assert {
    condition     = alltrue([for f in values(local.own_functions) : f.service == "reservations"])
    error_message = "A component must not deploy the functions of another one."
  }

  assert {
    condition     = !contains(keys(local.own_functions), "ingest-events")
    error_message = "The data lake is another component."
  }
}

run "each_step_only_reaches_its_folders" {
  command = apply

  assert {
    condition = jsonencode({
      for name in ["ingest-events", "validate-events", "curate-events"] : name => sort(flatten([
        for s in local.statements_from_uses[name] : [
          for action in s.actions : [for r in s.resources : "${action} ${r}"]
        ] if startswith(s.actions[0], "s3:") && !contains(s.resources, var.data_lake.bucket_arn)
      ]))
      }) == jsonencode({
      ingest-events = [
        "s3:AbortMultipartUpload arn:aws:s3:::lake/raw/events/*",
        "s3:PutObject arn:aws:s3:::lake/raw/events/*",
      ]
      validate-events = [
        "s3:AbortMultipartUpload arn:aws:s3:::lake/rejected/events/*",
        "s3:AbortMultipartUpload arn:aws:s3:::lake/trusted/events/*",
        "s3:GetObject arn:aws:s3:::lake/raw/events/*",
        "s3:PutObject arn:aws:s3:::lake/rejected/events/*",
        "s3:PutObject arn:aws:s3:::lake/trusted/events/*",
      ]
      curate-events = [
        "s3:AbortMultipartUpload arn:aws:s3:::lake/athena-results/*",
        "s3:AbortMultipartUpload arn:aws:s3:::lake/curated/events/*",
        "s3:DeleteObject arn:aws:s3:::lake/curated/events/*",
        "s3:GetObject arn:aws:s3:::lake/athena-results/*",
        "s3:GetObject arn:aws:s3:::lake/curated/events/*",
        "s3:GetObject arn:aws:s3:::lake/trusted/events/*",
        "s3:ListMultipartUploadParts arn:aws:s3:::lake/athena-results/*",
        "s3:ListMultipartUploadParts arn:aws:s3:::lake/curated/events/*",
        "s3:PutObject arn:aws:s3:::lake/athena-results/*",
        "s3:PutObject arn:aws:s3:::lake/curated/events/*",
      ]
    })
    error_message = "Nobody may change or delete raw/ and trusted/ after writing them."
  }

  assert {
    condition = alltrue(flatten([
      for name, statements in local.statements_from_uses : [
        for s in statements : length(s.conditions) == 1 if contains(s.actions, "s3:ListBucket")
      ]
    ]))
    error_message = "Listing must be limited to the folders that the function reads."
  }

  assert {
    condition     = !anytrue(flatten([for statements in local.statements_from_uses : [for s in statements : contains(s.resources, "*")]]))
    error_message = "No permission may apply to every resource."
  }
}

run "functions_receive_what_their_code_reads" {
  command = apply

  assert {
    condition = alltrue([
      for name in ["ingest-events", "validate-events", "curate-events"] :
      local.functions[name].environment.BUCKET_DATALAKE == var.data_lake.bucket_name
    ])
    error_message = "The three steps need the bucket."
  }

  assert {
    condition = (
      local.functions["curate-events"].environment.ATHENA_WORKGROUP == var.data_lake.workgroup_name &&
      local.functions["curate-events"].environment.LAKE_DATABASE == var.data_lake.database_name &&
      local.functions["curate-events"].environment.CURATE_MIN_NEW_EVENTS == "500" &&
      local.functions["curate-events"].environment.CURATE_MAX_AGE_MINUTES == "15"
    )
    error_message = "Curate needs the workgroup, the database and its two rules."
  }

  assert {
    condition = toset([
      for variable in keys(local.functions["curate-events"].environment) : variable if startswith(variable, "FUNCTION_BUILD_")
      ]) == toset([
      for name, f in local.implemented_functions : "FUNCTION_${upper(replace(name, "-", "_"))}" if startswith(f.entry, "data-marts/")
    ])
    error_message = "Curate must start every mart builder that exists, and no other."
  }
}

run "each_package_is_uploaded_once" {
  command = apply

  assert {
    condition     = toset(keys(aws_s3_object.package)) == toset([for name, f in local.own_functions : try(f.service, name)])
    error_message = "There must be one package per service, shared by its functions, and one per independent Lambda."
  }

  assert {
    condition = alltrue([
      for name in ["ingest-events", "validate-events", "curate-events"] :
      endswith(local.functions[name].package_file, "backend/data-lake/architecture/${name}/target/${name}.jar")
    ])
    error_message = "Each step of the lake must be deployed from its own package."
  }
}

run "each_mart_builder_only_reaches_its_own_mart" {
  command = apply

  variables {
    folder   = "data-marts"
    settings = {}
    tables = {
      for name in ["bookings-mart", "bookings-totals-mart", "demand-mart", "zones-mart"] : name => {
        name       = name
        arn        = "arn:aws:dynamodb:us-east-1:000000000000:table/${name}"
        index_arns = "arn:aws:dynamodb:us-east-1:000000000000:table/${name}/index/*"
      }
    }
    orders = {
      bucket_name   = "orders"
      bucket_arn    = "arn:aws:s3:::orders"
      database_name = "urbanmove_dev_orders"
      catalog_arns  = ["arn:aws:glue:us-east-1:000000000000:table/urbanmove_dev_orders/*"]
    }
    aurora = {
      cluster_arn   = "arn:aws:rds:us-east-1:000000000000:cluster:marts"
      secret_arn    = "arn:aws:secretsmanager:us-east-1:000000000000:secret:marts"
      database_name = "marts"
    }
    neptune = {
      endpoint = "rides:8182"
      data_arn = "arn:aws:neptune-db:us-east-1:000000000000:cluster-RIDES/*"
      network  = { subnet_ids = ["subnet-1"], security_group_ids = ["sg-1"] }
    }
  }

  assert {
    condition     = [for name, f in local.functions : name if f.network != null] == ["build-rides-mart"]
    error_message = "Only the builder of rides needs the private network."
  }

  assert {
    condition = {
      for name, statements in local.statements_from_uses : name => sort(distinct(flatten([
        for s in statements : [for r in s.resources : r if anytrue([for mart in ["dynamodb", "rds", "neptune-db"] : startswith(r, "arn:aws:${mart}:")])]
      ]))) if !contains(["build-maintenance-mart", "build-relocation-mart"], name)
      } == {
      build-fleet-mart    = tolist(["arn:aws:rds:us-east-1:000000000000:cluster:marts"])
      build-rides-mart    = tolist(["arn:aws:neptune-db:us-east-1:000000000000:cluster-RIDES/*"])
      build-demand-mart   = tolist(["arn:aws:dynamodb:us-east-1:000000000000:table/demand-mart", "arn:aws:dynamodb:us-east-1:000000000000:table/demand-mart/index/*"])
      build-zones-mart    = tolist(["arn:aws:dynamodb:us-east-1:000000000000:table/zones-mart", "arn:aws:dynamodb:us-east-1:000000000000:table/zones-mart/index/*"])
      build-bookings-mart = tolist(["arn:aws:dynamodb:us-east-1:000000000000:table/bookings-mart", "arn:aws:dynamodb:us-east-1:000000000000:table/bookings-mart/index/*", "arn:aws:dynamodb:us-east-1:000000000000:table/bookings-totals-mart", "arn:aws:dynamodb:us-east-1:000000000000:table/bookings-totals-mart/index/*"])
    }
    error_message = "A builder must not reach the database of another mart."
  }

  assert {
    condition = !anytrue(flatten([
      for statements in local.statements_from_uses : [
        for s in statements : contains(s.actions, "s3:DeleteObject") && anytrue([for r in s.resources : startswith(r, "arn:aws:s3:::lake/")])
      ]
    ]))
    error_message = "No mart builder may delete files of the lake."
  }

  assert {
    condition = (
      local.functions["build-fleet-mart"].environment.AURORA_CLUSTER_ARN == var.aurora.cluster_arn &&
      local.functions["build-rides-mart"].environment.NEPTUNE_ENDPOINT == "rides:8182" &&
      local.functions["build-relocation-mart"].environment.ORDERS_DATABASE == "urbanmove_dev_orders" &&
      local.functions["build-relocation-mart"].environment.BUCKET_ORDERS == "orders" &&
      local.functions["build-bookings-mart"].environment.TABLE_BOOKINGS_TOTALS_MART == "bookings-totals-mart"
    )
    error_message = "Each builder needs the address of its mart."
  }

  assert {
    condition     = toset(keys(aws_cloudwatch_metric_alarm.invoked_failing)) == toset(keys(local.own_functions))
    error_message = "A builder that fails must raise an alarm: nobody waits for its answer."
  }
}

run "without_the_device_authorizer_the_telemetry_queue_has_no_route" {
  command = apply

  variables {
    folder    = "services/telemetry"
    data_lake = null
    settings  = {}
  }

  assert {
    condition     = contains(keys(module.api_consumer), "telemetry-report-readings") && length(module.queue_route) == 0
    error_message = "A route that nobody guards must not exist."
  }
}

run "with_the_device_authorizer_the_api_fills_the_telemetry_queue" {
  command = apply

  variables {
    folder    = "services/telemetry"
    data_lake = null
    settings  = {}
    context = {
      account_id           = "000000000000"
      name_prefix          = "urbanmove-dev"
      execution_role_arn   = null
      event_bus_name       = "urbanmove-dev-bus"
      event_bus_arn        = "arn:aws:events:us-east-1:000000000000:event-bus/urbanmove-dev-bus"
      alarms_topic_arn     = "arn:aws:sns:us-east-1:000000000000:alarms"
      packages_bucket      = "packages"
      api_id               = "api"
      device_authorizer_id = "device-key"
    }
  }

  assert {
    condition     = keys(module.queue_route) == ["telemetry-report-readings"] && !contains(keys(module.bus_consumer), "telemetry-report-readings")
    error_message = "The queue must be filled by the API and not by the bus."
  }
}
