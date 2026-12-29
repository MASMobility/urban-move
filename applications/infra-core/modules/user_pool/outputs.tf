output "id" {
  description = "User pool id."
  value       = aws_cognito_user_pool.user_pool.id
}

output "arn" {
  description = "User pool ARN."
  value       = aws_cognito_user_pool.user_pool.arn
}

output "client_id" {
  description = "App client id."
  value       = aws_cognito_user_pool_client.apps.id
}

output "jwt" {
  description = "Issuer and audience the API uses to validate tokens."
  value = {
    issuer   = "https://${aws_cognito_user_pool.user_pool.endpoint}"
    audience = [aws_cognito_user_pool_client.apps.id]
  }
}
