mock_provider "aws" {
  mock_data "aws_iam_policy_document" {
    defaults = {
      json = "{\"Version\":\"2012-10-17\",\"Statement\":[]}"
    }
  }
}

variables {
  function = {
    name         = "urbanmove-test-dev-fleet-mart-builder"
    handler      = "com.urbanmove.fleet.FleetMartBuilder::handleRequest"
    package_file = "main.tf"
  }
  queue_name     = "urbanmove-test-dev-fleet-mart"
  event_bus_name = "urbanmove-test-dev-bus"
  detail_types   = ["VehicleStatusChanged", "VehicleRetired"]
  mart = {
    name                     = "urbanmove-test-dev-fleet-mart"
    hash_key                 = "vehicleId"
    attributes               = { vehicleId = "S", geohash = "S" }
    global_secondary_indexes = [{ name = "by-geohash", hash_key = "geohash" }]
  }
}

run "builds_table_and_consumer" {
  command = plan

  assert {
    condition     = output.table_name == "urbanmove-test-dev-fleet-mart"
    error_message = "Mart table must use the given name."
  }

  assert {
    condition     = module.table.stream_arn == null
    error_message = "Marts do not need streams."
  }
}
