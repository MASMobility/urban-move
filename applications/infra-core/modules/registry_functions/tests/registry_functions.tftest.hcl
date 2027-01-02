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
    account_id          = "000000000000"
    name_prefix         = "urbanmove-dev"
    execution_role_arn  = null
    event_bus_name      = "urbanmove-dev-bus"
    event_bus_arn       = "arn:aws:events:us-east-1:000000000000:event-bus/urbanmove-dev-bus"
    alarms_topic_arn    = "arn:aws:sns:us-east-1:000000000000:alarms"
    packages_bucket     = "packages"
    api_id              = "abc123"
    api_execution_arn   = "arn:aws:execute-api:us-east-1:000000000000:abc123"
    jwt_authorizer_id   = "jwt1"
    user_pool_id        = "us-east-1_Test12345"
    user_pool_arn       = "arn:aws:cognito-idp:us-east-1:000000000000:userpool/us-east-1_Test12345"
    user_pool_client_id = "client1"
    sign_up_client_id   = "client2"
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

run "only_the_public_routes_of_the_contract_work_without_a_token" {
  command = plan

  assert {
    condition = toset([
      for name, f in local.registered_routes : "${f.trigger.method} ${f.trigger.path}"
      if local.route_access[name].authorization_type == "NONE"
      ]) == toset(flatten([
        for path, methods in jsondecode(file("../../../../documents/contracts/api.json")).paths : [
          for method, operation in methods : "${upper(method)} ${path}" if try(join(",", operation["x-roles"]), "") == "public"
        ]
    ]))
    error_message = "A route is open only when api.json says so."
  }

  assert {
    condition = alltrue([
      for access in values(local.route_access) : access.authorizer_id == "jwt1" && length(access.allowed_roles) > 0
      if access.authorization_type != "NONE"
    ])
    error_message = "Every other route checks the token and tells its Lambda which roles may enter."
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
    condition     = !contains(keys(local.functions["curate-events"].environment), "FUNCTION_BUILD_ANALYTICS") || contains(keys(local.implemented_functions), "build-analytics")
    error_message = "Curate must not call a function that is not deployed."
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

run "identity_is_deployed_with_the_least_permissions" {
  command = apply

  variables {
    folder    = "services/identity"
    data_lake = null
    settings  = {}
  }

  assert {
    condition     = length(module.route) == 12 && keys(module.user_pool_trigger) == ["identity-on-confirmation", "identity-on-token"] && keys(module.bus_consumer) == ["identity-on-profile-deactivated"]
    error_message = "Identity has twelve routes, the triggers of a confirmed account and of a token, and one consumer."
  }

  assert {
    condition = alltrue([
      for name, f in local.functions : name == "identity-on-token" || try(f.environment.USER_POOL_ID == "us-east-1_Test12345" && f.environment.USER_POOL_CLIENT_ID == "client1" && f.environment.SIGN_UP_CLIENT_ID == "client2", false)
    ])
    error_message = "Every Lambda of Identity talks to the user pool, except the one that only changes the token."
  }

  assert {
    condition = toset([
      for name, statements in local.statements_from_uses : name
      if contains(flatten(statements[*].actions), "cognito-idp:AdminAddUserToGroup") && contains(keys(local.route_access), name) && local.route_access[name].authorization_type == "NONE"
    ]) == toset([])
    error_message = "A route without token must never be able to change roles."
  }

  assert {
    condition     = local.statements_from_uses["identity-on-token"] == []
    error_message = "Changing a token needs no permission."
  }

  assert {
    condition = alltrue([
      for action in ["cognito-idp:AdminInitiateAuth", "cognito-idp:AdminSetUserPassword", "cognito-idp:AdminUserGlobalSignOut"] :
      contains(flatten(local.statements_from_uses["identity-change-password"][*].actions), action)
    ])
    error_message = "Changing a password checks the current one, saves the new one and closes the sessions."
  }

  assert {
    condition     = local.statements_from_uses["identity-register-user"] == []
    error_message = "Registering uses the public operations of Cognito, which need no permission."
  }

  assert {
    condition     = aws_lambda_permission.user_pool["identity-on-confirmation"].source_arn == var.context.user_pool_arn && aws_lambda_permission.user_pool["identity-on-confirmation"].qualifier == "live"
    error_message = "Only our user pool may call the trigger."
  }
}
