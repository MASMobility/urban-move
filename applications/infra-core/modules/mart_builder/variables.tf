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

variable "queue_name" {
  description = "Full name of the consumer queue, already prefixed (trigger.queue in functions.json). The DLQ is <queue_name>-dlq."
  type        = string
}

variable "event_bus_name" {
  description = "EventBridge bus to subscribe to (event_bus.name)."
  type        = string
}

variable "detail_types" {
  description = "Event types to consume (consumes in functions.json), matched on detail-type."
  type        = list(string)
  default     = []
}

variable "event_pattern" {
  description = "Full EventBridge pattern (JSON). Overrides detail_types when set."
  type        = string
  default     = null
}

variable "batch_size" {
  description = "Messages per Lambda invocation."
  type        = number
  default     = 10
}

variable "max_batching_window_seconds" {
  description = "Wait up to this long to fill a batch."
  type        = number
  default     = 0
}

variable "max_receive_count" {
  description = "Deliveries before a message goes to the DLQ."
  type        = number
  default     = 5
}

variable "message_retention_days" {
  description = "Days the main queue keeps a message."
  type        = number
  default     = 4
}

variable "dlq_retention_days" {
  description = "Days the DLQ keeps a failed event, long enough to inspect and replay it. SQS allows at most 14."
  type        = number
  default     = 14
}

variable "maximum_concurrency" {
  description = "Cap on concurrent Lambda pollers for this queue (2-1000); null means no cap."
  type        = number
  default     = null
}

variable "mart" {
  description = "Read-model table this builder keeps up to date (same fields as modules/dynamodb_table). PITR is off by default: a mart can be rebuilt from the events."
  type = object({
    name       = string
    hash_key   = string
    range_key  = optional(string)
    attributes = map(string)
    global_secondary_indexes = optional(list(object({
      name               = string
      hash_key           = string
      range_key          = optional(string)
      projection_type    = optional(string, "ALL")
      non_key_attributes = optional(list(string))
    })), [])
    ttl_attribute          = optional(string)
    point_in_time_recovery = optional(bool, false)
  })
}

variable "alarm_actions" {
  description = "ARNs notified by the consumer's DLQ alarm (see modules/event_consumer)."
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
