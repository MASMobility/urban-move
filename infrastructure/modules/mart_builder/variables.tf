variable "function" {
  description = "Lambda settings, one-to-one with a backend/functions.json entry (see modules/lambda_function for each field)."
  type = object({
    name                 = string
    handler              = string
    package_file         = string
    runtime              = optional(string, "java21")
    memory_mb            = optional(number, 512)
    timeout_seconds      = optional(number, 15)
    reserved_concurrency = optional(number, -1)
    environment          = optional(map(string), {})
    snap_start           = optional(bool, false)
    policy_statements = optional(list(object({
      actions   = list(string)
      resources = list(string)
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
  description = "EventBridge bus to subscribe to (urbanmove-bus, TF-05)."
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

variable "message_retention_seconds" {
  description = "Retention of the main queue."
  type        = number
  default     = 345600 # 4 days
}

variable "dlq_retention_seconds" {
  description = "Retention of the DLQ, long enough to inspect and replay failed events."
  type        = number
  default     = 1209600 # 14 days
}

variable "maximum_concurrency" {
  description = "Cap on concurrent Lambda pollers for this queue (2-1000); null means no cap."
  type        = number
  default     = null
}

variable "mart" {
  description = "Read-model table this builder keeps up to date (same fields as modules/dynamodb_table)."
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
    point_in_time_recovery = optional(bool, false) # rebuildable from the bus/lake
  })
}

variable "alarm_actions" {
  description = "ARNs notified by the consumer's DLQ alarm (see modules/event_consumer)."
  type        = list(string)
  default     = []
}
