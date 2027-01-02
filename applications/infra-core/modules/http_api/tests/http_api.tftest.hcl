mock_provider "aws" {
  mock_resource "aws_apigatewayv2_api" {
    defaults = {
      execution_arn = "arn:aws:execute-api:us-east-1:000000000000:abc123"
    }
  }

  mock_resource "aws_cloudwatch_log_group" {
    defaults = {
      arn = "arn:aws:logs:us-east-1:000000000000:log-group:/aws/apigateway/test"
    }
  }
}

variables {
  name = "urbanmove-dev-api"
}

run "minimal_api_has_default_throttling_and_no_authorizers" {
  command = plan

  assert {
    condition     = aws_apigatewayv2_api.this.protocol_type == "HTTP"
    error_message = "Must be an HTTP API."
  }

  assert {
    condition     = aws_apigatewayv2_stage.default.name == "$default" && aws_apigatewayv2_stage.default.default_route_settings[0].throttling_rate_limit == 50
    error_message = "Default stage must apply stage-wide throttling."
  }

  assert {
    condition     = length(aws_apigatewayv2_authorizer.jwt) == 0 && length(aws_apigatewayv2_authorizer.device) == 0
    error_message = "No authorizer without inputs."
  }
}

run "the_browser_may_send_every_header_of_the_contract" {
  command = plan

  variables {
    cors_allow_origins = ["http://localhost:4321"]
  }

  assert {
    condition = length(setsubtract(
      [for p in values(jsondecode(file("../../../../documents/contracts/api.json")).components.parameters) : lower(p.name) if p.in == "header"],
      aws_apigatewayv2_api.this.cors_configuration[0].allow_headers
    )) == 0
    error_message = "CORS must allow every header parameter of api.json, or the browser blocks the request."
  }
}

run "jwt_authorizer_uses_cognito_issuer" {
  command = plan

  variables {
    jwt = {
      issuer   = "https://cognito-idp.us-east-1.amazonaws.com/us-east-1_abc"
      audience = ["client1"]
    }
  }

  assert {
    condition     = aws_apigatewayv2_authorizer.jwt[0].jwt_configuration[0].issuer == "https://cognito-idp.us-east-1.amazonaws.com/us-east-1_abc"
    error_message = "JWT authorizer must use the Cognito issuer."
  }
}

run "device_authorizer_reads_key_header_and_route_override" {
  command = apply

  variables {
    device_authorizer = {
      function_name = "urbanmove-dev-telemetry-authorize-device"
      alias_name    = "live"
      invoke_arn    = "arn:aws:apigateway:us-east-1:lambda:path/2015-03-31/functions/arn:aws:lambda:us-east-1:000000000000:function:x/invocations"
    }
    route_throttling = {
      "POST /telemetry/readings" = { rate_limit = 200, burst_limit = 400 }
    }
  }

  assert {
    condition     = tolist(aws_apigatewayv2_authorizer.device[0].identity_sources)[0] == "$request.header.x-api-key" && aws_apigatewayv2_authorizer.device[0].enable_simple_responses
    error_message = "Device authorizer must read x-api-key with simple responses."
  }

  assert {
    condition     = startswith(aws_lambda_permission.device_authorizer[0].source_arn, "arn:aws:execute-api:us-east-1:000000000000:abc123/authorizers/")
    error_message = "Authorizer permission must be scoped to the authorizer."
  }

  assert {
    condition     = one(aws_apigatewayv2_stage.default.route_settings).throttling_rate_limit == 200
    error_message = "Route override must be applied."
  }
}
