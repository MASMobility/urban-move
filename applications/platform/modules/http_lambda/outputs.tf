output "function_name" {
  description = "Lambda function name."
  value       = module.function.function_name
}

output "function_arn" {
  description = "Lambda function ARN."
  value       = module.function.function_arn
}

output "route_id" {
  description = "API Gateway route id."
  value       = aws_apigatewayv2_route.this.id
}
