output "graphql_url" {
  description = "URL where the dashboard sends its queries and opens its subscriptions."
  value       = aws_appsync_graphql_api.this.uris["GRAPHQL"]
}
