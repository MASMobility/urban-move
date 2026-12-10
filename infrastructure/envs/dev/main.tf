# dev environment: the root that wires every UrbanMove stack together.
# Each person deploys it in their own account/session when needed and
# destroys it afterwards (ADR-0002); state lives in their own bucket
# created by ../../bootstrap.

provider "aws" {
  region = var.region

  # AWS Emulator: endpoint comes from AWS_ENDPOINT_URL (https://127.0.0.1:9297, ADR-0008).
  skip_credentials_validation = var.target == "emulator"
  skip_requesting_account_id  = var.target == "emulator"
  s3_use_path_style           = var.target == "emulator"

  default_tags {
    tags = local.tags
  }
}

locals {
  # e.g. urbanmove-sergio-dev-<resource>
  name_prefix = "urbanmove-${var.owner}-${var.environment}"

  # Root of this deployment's SSM parameters, e.g. /urbanmove/sergio/dev
  ssm_prefix = "/urbanmove/${var.owner}/${var.environment}"

  tags = {
    Project     = "urbanmove"
    Owner       = var.owner
    Environment = var.environment
    ManagedBy   = "terraform"
  }
}

# Execution role shared by Lambdas, Pipes and Scheduler in AWS Academy (LabRole).
data "aws_iam_role" "lab" {
  count = var.lab_role_name == null ? 0 : 1
  name  = var.lab_role_name
}

locals {
  # null when modules must create their own roles (AWS Emulator / real AWS).
  execution_role_arn = var.lab_role_name == null ? null : data.aws_iam_role.lab[0].arn
}

# Stacks wired by later tasks. Every module receives name_prefix, tags,
# execution_role_arn and ssm_prefix from here.
#   TF-03 Cognito            module "cognito"
#   TF-07 Data lake          module "lake" (raw/, trusted/, curated/; Kinesis + Firehose for telemetry)
#   Lambdas from backend/functions.json (status implemented)

# TF-04: the single HTTP API. Routes come from http_lambda modules.
module "api" {
  source = "../../modules/http_api"

  name               = "${local.name_prefix}-api"
  tags               = local.tags
  log_retention_days = var.log_retention_days
  cors_allow_origins = var.cors_allow_origins
  throttling         = var.api_throttling

  # TODO(TF-03): set from module.cognito outputs (issuer, app client ids).
  jwt = null

  # Set when telemetry-authorize-device exists; it reads x-api-key (ADR-0007).
  device_authorizer = null
}

# TF-05: the domain event bus, with an archive for replay.
module "bus" {
  source = "../../modules/event_bus"

  name                   = "${local.name_prefix}-bus"
  archive_retention_days = var.bus_archive_retention_days
  tags                   = local.tags
}

# Operational alarms (one per consumer DLQ) notify this topic.
resource "aws_sns_topic" "alarms" {
  name              = "${local.name_prefix}-alarms"
  kms_master_key_id = "alias/aws/sns"
}

resource "aws_sns_topic_subscription" "alarms_email" {
  count = var.alarm_email == null ? 0 : 1

  topic_arn = aws_sns_topic.alarms.arn
  protocol  = "email"
  endpoint  = var.alarm_email
}

locals {
  # Only implemented functions have a jar to deploy (backend/<service>/target/<service>.jar).
  functions = {
    for f in jsondecode(file("${path.module}/../../../backend/functions.json")).functions :
    f.name => f if f.status == "implemented"
  }

  # SQS consumers. Mart builders (data-platform-build-*) also need their mart
  # table, so they use modules/mart_builder and are wired with the marts (TF-10).
  sqs_consumers = {
    for name, f in local.functions : name => f
    if f.trigger.type == "sqs" && !startswith(name, "data-platform-build-")
  }
}

# TF-06: the only three service tables (ADR-0004), keys from db/README.md.
# Each one publishes through its own outbox Pipe (stream -> bus).
locals {
  service_tables = {
    reservations = {
      hash_key   = "vehicleId"
      attributes = { vehicleId = "S", userId = "S" }
      indexes    = [{ name = "by-user", hash_key = "userId" }]
      ttl        = "ttl" # cleanup safety net only; Scheduler expires reservations (ADR-0005)
    }
    maintenance-orders = {
      hash_key   = "orderId" # order items and VEHICLE#<id> lock items
      attributes = { orderId = "S", status = "S" }
      indexes    = [{ name = "by-status", hash_key = "status" }] # sparse: lock items have no status
      ttl        = null
    }
    relocation-orders = {
      hash_key   = "orderId"
      attributes = { orderId = "S" }
      indexes    = []
      ttl        = null
    }
  }

  # IAM actions for the `uses` access levels of functions.json.
  dynamodb_actions = {
    read      = ["dynamodb:GetItem", "dynamodb:Query", "dynamodb:BatchGetItem"]
    write     = ["dynamodb:PutItem", "dynamodb:UpdateItem", "dynamodb:DeleteItem", "dynamodb:ConditionCheckItem"]
    readwrite = ["dynamodb:GetItem", "dynamodb:Query", "dynamodb:BatchGetItem", "dynamodb:PutItem", "dynamodb:UpdateItem", "dynamodb:DeleteItem", "dynamodb:ConditionCheckItem"]
  }
}

module "table" {
  source   = "../../modules/dynamodb_table"
  for_each = local.service_tables

  name                     = "${local.name_prefix}-${each.key}"
  hash_key                 = each.value.hash_key
  attributes               = each.value.attributes
  global_secondary_indexes = each.value.indexes
  ttl_attribute            = each.value.ttl
  stream_view_type         = "NEW_IMAGE"
  tags                     = local.tags
}

module "outbox" {
  source   = "../../modules/outbox_pipe"
  for_each = local.service_tables

  name          = "${local.name_prefix}-${each.key}-outbox"
  stream_arn    = module.table[each.key].stream_arn
  event_bus_arn = module.bus.arn
  event_source  = "urbanmove.${each.key}"
  role_arn      = local.execution_role_arn
  alarm_actions = [aws_sns_topic.alarms.arn]
  tags          = local.tags
}

# One queue + DLQ (+ alarm) per consumer, subscribed to the bus by detail-type.
module "consumer" {
  source   = "../../modules/event_consumer"
  for_each = local.sqs_consumers

  queue_name         = "${local.name_prefix}-${each.value.trigger.queue}"
  event_bus_name     = module.bus.name
  detail_types       = each.value.consumes
  role_arn           = local.execution_role_arn
  log_retention_days = var.log_retention_days
  alarm_actions      = [aws_sns_topic.alarms.arn]
  tags               = local.tags

  function = {
    name                 = "${local.name_prefix}-${each.key}"
    handler              = each.value.handler
    package_file         = "${path.module}/../../../backend/${each.value.service}/target/${each.value.service}.jar"
    memory_mb            = try(each.value.memoryMb, 512)
    timeout_seconds      = try(each.value.timeoutSeconds, 15)
    reserved_concurrency = try(each.value.reservedConcurrency, -1)
    environment = merge(
      { EVENT_BUS_NAME = module.bus.name },
      { for u in try(each.value.uses, []) : "TABLE_${upper(replace(u.name, "-", "_"))}" => module.table[u.name].name if u.kind == "dynamodb" && contains(keys(local.service_tables), u.name) }
    )
    # TODO(TF-07/TF-10): `uses` of marts, buckets and Athena once those resources exist.
    policy_statements = concat(
      length(try(each.value.publishes, [])) == 0 ? [] : [{
        actions   = ["events:PutEvents"]
        resources = [module.bus.arn]
      }],
      [for u in try(each.value.uses, []) : {
        actions   = local.dynamodb_actions[u.access]
        resources = [module.table[u.name].arn, module.table[u.name].index_arns]
      } if u.kind == "dynamodb" && contains(keys(local.service_tables), u.name)]
    )
  }
}
