variable "name" {
  description = "Service name, as in the \"service\" field of functions.json (for example reservations)."
  type        = string
}

variable "platform" {
  description = "Shared resources the service runs on, passed down from the stack."
  type = object({
    name_prefix        = string
    event_bus_name     = string
    event_bus_arn      = string
    role_arn           = string
    alarm_topic_arn    = string
    log_retention_days = number
    snap_start         = bool
    artifacts_dir      = string
    functions          = any
    tags               = map(string)
  })
}

variable "table" {
  description = "The service's own table, or null when it owns none (ADR-0003). Its stream feeds the outbox Pipe (ADR-0006)."
  type = object({
    hash_key   = string
    range_key  = optional(string)
    attributes = map(string)
    indexes = optional(list(object({
      name      = string
      hash_key  = string
      range_key = optional(string)
    })), [])
  })
  default = null
}
