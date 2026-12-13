variable "name" {
  description = "API name, e.g. urbanmove-<owner>-dev-api."
  type        = string
}

variable "tags" {
  description = "Extra tags."
  type        = map(string)
  default     = {}
}

variable "log_retention_days" {
  description = "Access log retention."
  type        = number
  default     = 7
}

variable "cors_allow_origins" {
  description = "Origins of the Astro apps allowed by CORS. Empty disables CORS."
  type        = list(string)
  default     = []
}

variable "throttling" {
  description = "Stage-wide throttling applied to every route (requests per second and burst)."
  type = object({
    rate_limit  = number
    burst_limit = number
  })
  default = {
    rate_limit  = 50
    burst_limit = 100
  }

  validation {
    condition     = var.throttling.rate_limit > 0 && var.throttling.burst_limit > 0
    error_message = "Throttling limits must be positive."
  }
}

variable "route_throttling" {
  description = "Per-route throttling overrides keyed by route key (\"POST /telemetry/readings\"). Each route must exist."
  type = map(object({
    rate_limit  = number
    burst_limit = number
  }))
  default = {}
}

variable "jwt" {
  description = "Cognito JWT authorizer: issuer (https://cognito-idp.<region>.amazonaws.com/<pool id>) and audience (app client ids). Null skips it."
  type = object({
    issuer   = string
    audience = list(string)
  })
  default = null
}

variable "device_authorizer" {
  description = "Lambda REQUEST authorizer that checks the per-device key (x-api-key, as in api.json) on telemetry routes: function_name, alias_name and invoke_arn are outputs of its lambda_function. Null skips it."
  type = object({
    function_name     = string
    alias_name        = string
    invoke_arn        = string
    header            = optional(string, "x-api-key")
    cache_ttl_seconds = optional(number, 300)
  })
  default = null
}
