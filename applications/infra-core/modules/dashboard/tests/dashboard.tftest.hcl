mock_provider "aws" {
  mock_resource "aws_appsync_graphql_api" {
    defaults = {
      arn  = "arn:aws:appsync:us-east-1:000000000000:apis/api1"
      uris = { GRAPHQL = "https://endpoint1.appsync-api.us-east-1.amazonaws.com/graphql" }
    }
  }

  mock_data "aws_iam_policy_document" {
    defaults = {
      json = "{\"Version\":\"2012-10-17\",\"Statement\":[]}"
    }
  }

  mock_resource "aws_iam_role" {
    defaults = {
      arn = "arn:aws:iam::000000000000:role/test"
    }
  }
}

variables {
  name           = "urbanmove-dev-dashboard"
  schema         = file("../../../../documents/contracts/dashboard.graphql")
  user_pool      = { id = "us-east-1_Test12345", client_id = "client1" }
  api_endpoint   = "https://abc123.execute-api.us-east-1.amazonaws.com"
  event_bus_name = "urbanmove-dev-bus"
}

run "only_staff_and_admin_may_read" {
  command = plan

  assert {
    condition = alltrue([
      for body in regexall("type (?:Query|Subscription) \\{([^}]*)\\}", var.schema)[*][0] :
      length(regexall("(?m)^  [a-z]", body)) == length(regexall("cognito_groups: \\[\"staff\", \"admin\"\\]", body))
    ])
    error_message = "Every query and subscription must name its groups, or any signed-in user could read it."
  }

  assert {
    condition     = can(regex("type Mutation \\{\\n  publishVehicleActivity[^}]*@aws_iam\\n\\}", var.schema))
    error_message = "Only AWS may publish; the browser can only listen."
  }
}

run "every_query_of_the_schema_has_an_answer" {
  command = plan

  assert {
    condition     = toset(keys(aws_appsync_resolver.query)) == toset(regexall("(?m)^  ([a-zA-Z]+)", regex("type Query \\{([^}]*)\\}", var.schema)[0])[*][0])
    error_message = "A query without a resolver always answers null."
  }

  assert {
    condition = alltrue([
      for resolver in values(aws_appsync_resolver.query) :
      contains(keys(jsondecode(file("../../../../documents/contracts/api.json")).paths), regex("resourcePath: '([^']+)'", resolver.code)[0])
    ])
    error_message = "Each query must read a route of api.json."
  }
}

run "every_event_shown_exists_and_is_about_a_vehicle" {
  command = plan

  assert {
    condition = alltrue([
      for event in local.activity_events :
      contains(jsondecode(file("../../../../documents/contracts/events.schema.json"))["$defs"]["${event}Data"].required, "vehicleId")
    ])
    error_message = "An event without vehicleId cannot be delivered."
  }

  assert {
    condition     = toset(keys(jsondecode(replace(aws_cloudwatch_event_target.activity.input_transformer[0].input_template, "/<([a-zA-Z]+)>/", "\"$1\"")))) == toset(["eventId", "eventType", "occurredAt", "vehicleId"])
    error_message = "The message carries no userId or any other data of the event."
  }
}

run "the_bus_publishes_through_the_graphql_endpoint" {
  command = apply

  assert {
    condition     = aws_cloudwatch_event_target.activity.arn == "arn:aws:appsync:us-east-1:000000000000:endpoints/graphql-api/endpoint1"
    error_message = "The target is the endpoint of the API, whose id is the one in its URL."
  }

  assert {
    condition     = aws_cloudwatch_event_target.activity.role_arn == "arn:aws:iam::000000000000:role/test"
    error_message = "EventBridge needs a role to call the API."
  }
}

run "academy_reuses_its_role" {
  command = apply

  variables {
    role_arn = "arn:aws:iam::000000000000:role/LabRole"
  }

  assert {
    condition     = length(aws_iam_role.publisher) == 0 && aws_cloudwatch_event_target.activity.role_arn == "arn:aws:iam::000000000000:role/LabRole"
    error_message = "AWS Academy cannot create roles."
  }
}
