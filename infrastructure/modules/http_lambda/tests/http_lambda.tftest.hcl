mock_provider "aws" {
  mock_data "aws_iam_policy_document" {
    defaults = {
      json = "{\"Version\":\"2012-10-17\",\"Statement\":[]}"
    }
  }
}

variables {
  function = {
    name         = "urbanmove-test-dev-reservations-create"
    handler      = "com.urbanmove.reservations.CreateReservationHandler::handleRequest"
    package_file = "main.tf"
  }
  api_id            = "abc123"
  api_execution_arn = "arn:aws:execute-api:us-east-1:000000000000:abc123"
  route_key         = "POST /reservations"
  authorizer_id     = "auth1"
  allowed_roles     = ["users", "admin"]
}

run "wires_route_with_authorizer_and_roles" {
  command = plan

  assert {
    condition     = aws_apigatewayv2_route.this.route_key == "POST /reservations" && aws_apigatewayv2_route.this.authorizer_id == "auth1"
    error_message = "Route must use the given key and authorizer."
  }

  assert {
    condition     = aws_lambda_permission.api.source_arn == "arn:aws:execute-api:us-east-1:000000000000:abc123/*/*"
    error_message = "Invoke permission must be scoped to the API."
  }

  assert {
    condition     = aws_lambda_permission.api.qualifier == "live"
    error_message = "Invoke permission must be on the alias that the route calls."
  }
}

run "public_route_drops_authorizer" {
  command = plan

  variables {
    authorization_type = "NONE"
  }

  assert {
    condition     = aws_apigatewayv2_route.this.authorizer_id == null
    error_message = "Public routes must not reference an authorizer."
  }
}

run "jwt_without_authorizer_fails" {
  command = plan

  variables {
    authorizer_id = null
  }

  expect_failures = [aws_apigatewayv2_route.this]
}
