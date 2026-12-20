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

variable "schedule_expression" {
  description = "rate(...) or cron(...), as trigger.expression in functions.json."
  type        = string

  validation {
    condition     = can(regex("^(rate|cron)\\(.+\\)$", var.schedule_expression))
    error_message = "schedule_expression must be rate(...) or cron(...)."
  }
}

variable "enabled" {
  description = "Turn the schedule off without destroying it (e.g. to save invocations in Academy)."
  type        = bool
  default     = true
}

variable "input" {
  description = "Optional constant JSON passed to the function on every run."
  type        = string
  default     = null
}

variable "log_archive" {
  description = "Firehose and role that copy the function's logs to the data lake (see modules/lambda_function); null keeps them in CloudWatch only."
  type = object({
    firehose_arn = string
    role_arn     = string
  })
  default = null
}

variable "alarm_actions" {
  description = "ARNs notified when every attempt of a run fails (e.g. an SNS topic); empty keeps the alarm in the console only."
  type        = list(string)
  default     = []
}
