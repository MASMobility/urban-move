locals {
  queries = {
    kpis        = templatefile("${path.module}/resolvers/read.js", { path = "/analytics/kpis" })
    zoneBalance = templatefile("${path.module}/resolvers/read.js", { path = "/analytics/zone-balance" })
    fleetHealth = file("${path.module}/resolvers/fleet-health.js")
  }
}

resource "aws_appsync_datasource" "http_api" {
  api_id = aws_appsync_graphql_api.this.id
  name   = "http_api"
  type   = "HTTP"

  http_config {
    endpoint = var.api_endpoint
  }
}

resource "aws_appsync_resolver" "query" {
  for_each = local.queries

  api_id      = aws_appsync_graphql_api.this.id
  type        = "Query"
  field       = each.key
  data_source = aws_appsync_datasource.http_api.name
  code        = each.value

  runtime {
    name            = "APPSYNC_JS"
    runtime_version = "1.0.0"
  }
}
