variable "folder" {
  description = "Folder of applications/backend whose functions are deployed, e.g. data-lake or services/reservations."
  type        = string
}

variable "context" {
  description = "What infra-core shares with every component: the outputs of modules/shared_context."
  type = object({
    account_id           = string
    name_prefix          = string
    execution_role_arn   = string
    event_bus_name       = string
    event_bus_arn        = string
    alarms_topic_arn     = string
    packages_bucket      = string
    api_id               = optional(string)
    device_authorizer_id = optional(string)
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

variable "orders" {
  description = "Bucket and Glue database of the Maintenance and Relocation marts. Null when no function uses them."
  type = object({
    bucket_name   = string
    bucket_arn    = string
    database_name = string
    catalog_arns  = list(string)
  })
  default = null
}

variable "aurora" {
  description = "Aurora cluster of the marts in SQL, reached through its Data API. Null when no function uses it."
  type = object({
    cluster_arn   = string
    secret_arn    = string
    database_name = string
  })
  default = null
}

variable "neptune" {
  description = "Neptune cluster of the Rides mart, and the private network its functions need to reach it. Null when no function uses it."
  type = object({
    endpoint = string
    data_arn = string
    network = object({
      subnet_ids         = list(string)
      security_group_ids = list(string)
    })
  })
  default = null
}

variable "tags" {
  description = "Extra tags."
  type        = map(string)
  default     = {}
}
