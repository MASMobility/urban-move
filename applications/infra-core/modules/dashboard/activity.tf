locals {
  activity_events = [
    "VehiclePurchased", "VehicleRetired", "VehicleStatusChanged", "VehicleBatteryLow", "VehicleAnomalyDetected",
    "VehicleReserved", "ReservationConfirmed", "ReservationCancelled", "ReservationExpired",
    "RideStarted", "RideFinished", "IncidentReported",
    "VehicleWithdrawnForMaintenance", "MaintenanceOrderUpdated", "VehicleReturnedToService",
  ]

  activity_fields = {
    eventId    = "$.detail.metadata.eventId"
    eventType  = "$.detail.metadata.eventType"
    occurredAt = "$.detail.metadata.occurredAt"
    vehicleId  = "$.detail.data.vehicleId"
  }

  endpoint_id  = regex("^https://([^.]+)\\.", aws_appsync_graphql_api.this.uris["GRAPHQL"])[0]
  endpoint_arn = replace(aws_appsync_graphql_api.this.arn, "/apis/.*/", "endpoints/graphql-api/${local.endpoint_id}")
}

resource "aws_appsync_datasource" "none" {
  api_id = aws_appsync_graphql_api.this.id
  name   = "none"
  type   = "NONE"
}

resource "aws_appsync_resolver" "publish" {
  api_id      = aws_appsync_graphql_api.this.id
  type        = "Mutation"
  field       = "publishVehicleActivity"
  data_source = aws_appsync_datasource.none.name
  code        = file("${path.module}/resolvers/publish.js")

  runtime {
    name            = "APPSYNC_JS"
    runtime_version = "1.0.0"
  }
}

resource "aws_cloudwatch_event_rule" "activity" {
  name           = "${var.name}-activity"
  event_bus_name = var.event_bus_name
  event_pattern  = jsonencode({ "detail-type" = local.activity_events })
  tags           = var.tags
}

resource "aws_cloudwatch_event_target" "activity" {
  rule           = aws_cloudwatch_event_rule.activity.name
  event_bus_name = var.event_bus_name
  arn            = local.endpoint_arn
  role_arn       = var.role_arn != null ? var.role_arn : aws_iam_role.publisher[0].arn

  input_transformer {
    input_paths    = local.activity_fields
    input_template = "{${join(", ", [for field in keys(local.activity_fields) : "\"${field}\": <${field}>"])}}"
  }

  appsync_target {
    graphql_operation = file("${path.module}/resolvers/publish.graphql")
  }

  retry_policy {
    maximum_event_age_in_seconds = 60
    maximum_retry_attempts       = 2
  }
}

resource "aws_cloudwatch_metric_alarm" "undelivered" {
  alarm_name          = "${var.name}-undelivered"
  alarm_description   = "EventBridge could not deliver an event to the dashboard; the event is safe in the data lake."
  namespace           = "AWS/Events"
  metric_name         = "FailedInvocations"
  dimensions          = { EventBusName = var.event_bus_name, RuleName = aws_cloudwatch_event_rule.activity.name }
  statistic           = "Sum"
  period              = 300
  evaluation_periods  = 1
  comparison_operator = "GreaterThanThreshold"
  threshold           = 0
  treat_missing_data  = "notBreaching"
  alarm_actions       = var.alarm_actions
  tags                = var.tags
}
