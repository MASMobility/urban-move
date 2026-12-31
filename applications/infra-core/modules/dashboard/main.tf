resource "aws_appsync_graphql_api" "this" {
  name                = var.name
  authentication_type = "AMAZON_COGNITO_USER_POOLS"
  schema              = var.schema
  query_depth_limit   = 5
  tags                = var.tags

  user_pool_config {
    user_pool_id        = var.user_pool.id
    app_id_client_regex = var.user_pool.client_id
    default_action      = "ALLOW"
  }

  additional_authentication_provider {
    authentication_type = "AWS_IAM"
  }
}
