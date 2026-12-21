output "api_id" {
  description = "HTTP API id, input of every http_lambda."
  value       = aws_apigatewayv2_api.this.id
}

output "execution_arn" {
  description = "Execution ARN, input of every http_lambda (invoke permission)."
  value       = aws_apigatewayv2_api.this.execution_arn
}

output "endpoint" {
  description = "Base URL of the API (the $default stage has no path prefix)."
  value       = aws_apigatewayv2_api.this.api_endpoint
}

output "jwt_authorizer_id" {
  description = "Cognito JWT authorizer id for user/staff/admin routes, or null."
  value       = one(aws_apigatewayv2_authorizer.jwt[*].id)
}

output "device_authorizer_id" {
  description = "Device-key authorizer id for POST /telemetry/readings (authorization_type CUSTOM), or null."
  value       = one(aws_apigatewayv2_authorizer.device[*].id)
}
