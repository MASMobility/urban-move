variable "function" {
  description = "Lambda settings, one-to-one with a applications/backend/functions.json entry (see modules/lambda_function for each field)."
  type = object({
    name         = string
    handler      = string
    package_file = string
    package_s3 = optional(object({
      bucket = string
      key    = string
    }))
    runtime              = optional(string, "java21")
    memory_mb            = optional(number, 512)
    timeout_seconds      = optional(number, 15)
    reserved_concurrency = optional(number, -1)
    environment          = optional(map(string), {})
    snap_start           = optional(bool, false)
    policy_statements = optional(list(object({
      actions   = list(string)
      resources = list(string)
      conditions = optional(list(object({
        test     = string
        variable = string
        values   = list(string)
      })), [])
    })), [])
  })
}

variable "role_arn" {
  description = "Existing execution role (LabRole in AWS Academy); null lets the module create one."
  type        = string
  default     = null
}

variable "log_retention_days" {
  description = "CloudWatch log retention."
  type        = number
  default     = 7
}

variable "tags" {
  description = "Extra tags."
  type        = map(string)
  default     = {}
}

variable "api_id" {
  description = "HTTP API (API Gateway v2) id (http_api.api_id)."
  type        = string
}

variable "api_execution_arn" {
  description = "Execution ARN of that API, to scope the invoke permission."
  type        = string
}

variable "route_key" {
  description = "Route as in functions.json trigger: \"<METHOD> <path>\", e.g. \"POST /reservations\"."
  type        = string
}

variable "authorization_type" {
  description = "NONE for public routes, JWT (Cognito authorizer) or CUSTOM (Lambda authorizer)."
  type        = string
  default     = "JWT"

  validation {
    condition     = contains(["NONE", "JWT", "CUSTOM"], var.authorization_type)
    error_message = "authorization_type must be NONE, JWT or CUSTOM."
  }
}

variable "authorizer_id" {
  description = "Authorizer id; required unless authorization_type is NONE."
  type        = string
  default     = null
}

variable "allowed_roles" {
  description = "x-roles: roles (Cognito groups users/staff/admin) allowed on this route. Exposed to the handler as ALLOWED_ROLES; the handler rejects any other role. Empty means any authenticated caller."
  type        = list(string)
  default     = []
}

variable "log_archive" {
  description = "Firehose and role that copy the function's logs to the data lake (see modules/lambda_function); null keeps them in CloudWatch only."
  type = object({
    firehose_arn = string
    role_arn     = string
  })
  default = null
}
