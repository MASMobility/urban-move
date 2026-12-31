mock_provider "aws" {
  mock_data "aws_iam_policy_document" {
    defaults = {
      json = "{\"Version\":\"2012-10-17\",\"Statement\":[]}"
    }
  }

  mock_resource "aws_iam_role" {
    defaults = {
      arn = "arn:aws:iam::000000000000:role/route"
    }
  }
}

variables {
  name          = "urbanmove-dev-telemetry-readings"
  api_id        = "api"
  route_key     = "POST /telemetry/readings"
  authorizer_id = "device-key"
  queue_url     = "https://sqs.us-east-1.amazonaws.com/000000000000/urbanmove-dev-telemetry-readings"
  queue_arn     = "arn:aws:sqs:us-east-1:000000000000:urbanmove-dev-telemetry-readings"
}

run "the_body_reaches_the_queue_as_it_arrives" {
  command = apply

  assert {
    condition = (
      aws_apigatewayv2_integration.this.integration_subtype == "SQS-SendMessage" &&
      aws_apigatewayv2_integration.this.request_parameters["MessageBody"] == "$request.body" &&
      aws_apigatewayv2_integration.this.request_parameters["QueueUrl"] == var.queue_url
    )
    error_message = "API Gateway must send the untouched body to the queue."
  }
}

run "nobody_enters_without_the_authorizer" {
  command = apply

  assert {
    condition     = aws_apigatewayv2_route.this.authorization_type == "CUSTOM" && aws_apigatewayv2_route.this.authorizer_id == "device-key"
    error_message = "The route must ask the authorizer."
  }
}

run "its_role_only_sends_to_its_queue" {
  command = apply

  assert {
    condition = (
      data.aws_iam_policy_document.send[0].statement[0].actions == toset(["sqs:SendMessage"]) &&
      data.aws_iam_policy_document.send[0].statement[0].resources == toset([var.queue_arn])
    )
    error_message = "The role must have one action on one queue."
  }
}

run "an_existing_role_is_used_instead_of_creating_one" {
  command = apply

  variables {
    role_arn = "arn:aws:iam::000000000000:role/LabRole"
  }

  assert {
    condition     = length(aws_iam_role.this) == 0 && aws_apigatewayv2_integration.this.credentials_arn == var.role_arn
    error_message = "AWS Academy cannot create roles."
  }
}
