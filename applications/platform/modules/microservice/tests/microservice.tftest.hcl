mock_provider "aws" {
  mock_data "aws_iam_policy_document" {
    defaults = {
      json = "{\"Version\":\"2012-10-17\",\"Statement\":[]}"
    }
  }
}

override_module {
  target = module.consumer
  outputs = {
    queue_url = "https://sqs.us-east-1.amazonaws.com/000000000000/q"
    dlq_arn   = "arn:aws:sqs:us-east-1:000000000000:q-dlq"
  }
}

variables {
  name = "reservations"
  platform = {
    name_prefix        = "urbanmove-test-dev"
    event_bus_name     = "urbanmove-test-dev-bus"
    event_bus_arn      = "arn:aws:events:us-east-1:000000000000:event-bus/urbanmove-test-dev-bus"
    role_arn           = null
    alarm_topic_arn    = "arn:aws:sns:us-east-1:000000000000:urbanmove-test-dev-alarms"
    log_retention_days = 7
    snap_start         = false
    artifacts_dir      = "."
    tags               = {}
    functions = [
      { name = "reservations-on-vehicle-retired", service = "reservations", status = "implemented", handler = "a::b", trigger = { type = "sqs", queue = "reservations-events" }, consumes = ["VehicleRetired"] },
      { name = "reservations-on-planned", service = "reservations", status = "planned", handler = "a::b", trigger = { type = "sqs", queue = "reservations-planned" }, consumes = ["X"] },
      { name = "reservations-create", service = "reservations", status = "implemented", handler = "a::b", trigger = { type = "http" } },
      { name = "rides-on-ride-started", service = "rides", status = "implemented", handler = "a::b", trigger = { type = "sqs", queue = "rides-events" }, consumes = ["RideStarted"] },
    ]
  }
}

run "owner_gets_table_outbox_and_only_its_consumers" {
  command = plan

  variables {
    table = {
      hash_key   = "vehicleId"
      attributes = { vehicleId = "S" }
    }
  }

  assert {
    condition     = length(module.table) == 1 && length(module.outbox) == 1
    error_message = "A table owner gets its table and its outbox Pipe."
  }

  assert {
    condition     = keys(module.consumer) == ["reservations-on-vehicle-retired"]
    error_message = "Only the service's implemented SQS functions become consumers."
  }
}

run "stateless_service_has_no_table" {
  command = plan

  assert {
    condition     = length(module.table) == 0 && length(module.outbox) == 0 && output.table_name == null
    error_message = "A service without a table gets neither table nor outbox."
  }
}
