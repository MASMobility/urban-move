variable "name" {
  description = "Full Pipe name, already prefixed (e.g. urbanmove-<owner>-dev-reservations-outbox). The DLQ is <name>-dlq."
  type        = string
}

variable "stream_arn" {
  description = "DynamoDB stream of the service table (dynamodb_table.stream_arn, NEW_IMAGE or NEW_AND_OLD_IMAGES)."
  type        = string
}

variable "event_bus_arn" {
  description = "Target bus (event_bus.arn)."
  type        = string
}

variable "event_source" {
  description = "EventBridge source of every event, e.g. urbanmove.reservations."
  type        = string
}

variable "role_arn" {
  description = "Existing role for the Pipe (LabRole in AWS Academy); null lets the module create a least-privilege one."
  type        = string
  default     = null
}

variable "batch_size" {
  description = "Stream records per batch."
  type        = number
  default     = 10
}

variable "maximum_retry_attempts" {
  description = "Retries of a failed batch before its records go to the DLQ."
  type        = number
  default     = 10
}

variable "alarm_actions" {
  description = "ARNs notified by the DLQ alarm (e.g. an SNS topic)."
  type        = list(string)
  default     = []
}

variable "tags" {
  description = "Extra tags."
  type        = map(string)
  default     = {}
}
