locals {
  http_api_timeout_limit_seconds = 30
  integration_timeout_ms         = (local.http_api_timeout_limit_seconds - 1) * 1000
}

module "function" {
  source = "../lambda_function"

  name                 = var.function.name
  handler              = var.function.handler
  package_file         = var.function.package_file
  package_s3           = var.function.package_s3
  runtime              = var.function.runtime
  memory_mb            = var.function.memory_mb
  timeout_seconds      = var.function.timeout_seconds
  reserved_concurrency = var.function.reserved_concurrency
  snap_start           = var.function.snap_start
  policy_statements    = var.function.policy_statements
  role_arn             = var.role_arn
  log_retention_days   = var.log_retention_days
  log_archive          = var.log_archive
  tags                 = var.tags

  environment = merge(
    var.function.environment,
    length(var.allowed_roles) > 0 ? { ALLOWED_ROLES = join(",", var.allowed_roles) } : {}
  )
}

resource "aws_apigatewayv2_integration" "this" {
  api_id                 = var.api_id
  integration_type       = "AWS_PROXY"
  integration_uri        = module.function.invoke_arn
  payload_format_version = "2.0"
  timeout_milliseconds   = local.integration_timeout_ms
}

resource "aws_apigatewayv2_route" "this" {
  api_id             = var.api_id
  route_key          = var.route_key
  target             = "integrations/${aws_apigatewayv2_integration.this.id}"
  authorization_type = var.authorization_type
  authorizer_id      = var.authorization_type == "NONE" ? null : var.authorizer_id

  lifecycle {
    precondition {
      condition     = var.authorization_type == "NONE" || var.authorizer_id != null
      error_message = "authorizer_id is required when authorization_type is not NONE."
    }
  }
}

resource "aws_lambda_permission" "api" {
  statement_id  = "AllowApiGatewayInvoke"
  action        = "lambda:InvokeFunction"
  function_name = module.function.function_name
  qualifier     = module.function.alias_name
  principal     = "apigateway.amazonaws.com"
  source_arn    = "${var.api_execution_arn}/*/*"
}
