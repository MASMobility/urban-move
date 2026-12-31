variable "name" {
  description = "GraphQL API name, e.g. urbanmove-dev-dashboard."
  type        = string
}

variable "schema" {
  description = "GraphQL schema: the content of documents/contracts/dashboard.graphql."
  type        = string
}

variable "user_pool" {
  description = "Cognito user pool that signs people in: its id and the app client whose tokens are accepted."
  type = object({
    id        = string
    client_id = string
  })
}

variable "api_endpoint" {
  description = "Base URL of the HTTP API that answers the queries."
  type        = string
}

variable "event_bus_name" {
  description = "Bus whose events are shown live."
  type        = string
}

variable "role_arn" {
  description = "Existing role that EventBridge uses to call the API (LabRole in AWS Academy); null lets the module create one."
  type        = string
  default     = null
}

variable "alarm_actions" {
  description = "SNS topics told when EventBridge cannot deliver an event to the API."
  type        = list(string)
  default     = []
}

variable "tags" {
  description = "Extra tags."
  type        = map(string)
  default     = {}
}
