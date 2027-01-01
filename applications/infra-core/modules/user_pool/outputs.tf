output "id" {
  description = "User pool id."
  value       = aws_cognito_user_pool.user_pool.id
}

output "arn" {
  description = "User pool ARN."
  value       = aws_cognito_user_pool.user_pool.arn
}

output "client_id" {
  description = "Id of the app client that logs people in."
  value       = aws_cognito_user_pool_client.apps.id
}

output "sign_up_client_id" {
  description = "Id of the app client that only creates and confirms accounts."
  value       = aws_cognito_user_pool_client.sign_up.id
}

output "jwt" {
  description = "Issuer and audience the API uses to validate tokens."
  value = {
    issuer   = "https://${aws_cognito_user_pool.user_pool.endpoint}"
    audience = [aws_cognito_user_pool_client.apps.id]
  }
}
