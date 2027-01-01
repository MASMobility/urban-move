variable "folder" {
  description = "Folder of applications/backend whose functions are deployed, e.g. data-lake or services/reservations."
  type        = string
}

variable "context" {
  description = "What infra-core shares with every component: the outputs of modules/shared_context."
  type = object({
    account_id          = string
    name_prefix         = string
    execution_role_arn  = string
    event_bus_name      = string
    event_bus_arn       = string
    alarms_topic_arn    = string
    packages_bucket     = string
    api_id              = string
    api_execution_arn   = string
    jwt_authorizer_id   = string
    user_pool_id        = string
    user_pool_arn       = string
    user_pool_client_id = string
    sign_up_client_id   = string
  })
}

variable "snap_start" {
  description = "Enable SnapStart on every Lambda to cut Java cold starts."
  type        = bool
}

variable "log_retention_days" {
  description = "CloudWatch log retention."
  type        = number
}

variable "settings" {
  description = "Extra environment variables: function name => variable => value."
  type        = map(map(string))
  default     = {}
}

variable "tables" {
  description = "Tables that the functions may use, by their name in functions.json."
  type = map(object({
    name       = string
    arn        = string
    index_arns = string
  }))
  default = {}
}

variable "data_lake" {
  description = "Data lake that the functions may use: the outputs of its module. Null when none of them does."
  type = object({
    bucket_name           = string
    bucket_arn            = string
    database_name         = string
    workgroup_name        = string
    workgroup_arn         = string
    catalog_arns          = list(string)
    default_database_arns = list(string)
    athena_results_prefix = string
  })
  default = null
}

variable "tags" {
  description = "Extra tags."
  type        = map(string)
  default     = {}
}
