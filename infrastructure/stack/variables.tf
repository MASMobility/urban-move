variable "owner" {
  description = "Short handle of the person deploying. Prefixes every resource name (ADR-0001)."
  type        = string

  validation {
    condition     = can(regex("^[a-z0-9-]{2,16}$", var.owner))
    error_message = "owner must be 2-16 lowercase letters, digits or hyphens."
  }
}

variable "environment" {
  description = "Environment name, part of resource names and tags."
  type        = string
}

variable "tags" {
  description = "Tags for every resource. The environment builds them, because its provider applies them as default_tags."
  type        = map(string)
}

variable "lab_role_name" {
  description = "Existing IAM role every Lambda/Pipe/Scheduler uses. AWS Academy cannot create roles, so it is LabRole there. Set to null on AWS Emulator or real AWS to let modules create their own roles."
  type        = string
  nullable    = true
}

variable "log_retention_days" {
  description = "CloudWatch log retention shared by every module."
  type        = number
}

variable "snap_start" {
  description = "Enable SnapStart on every Lambda to cut Java cold starts."
  type        = bool
}

variable "secrets" {
  description = "Secrets stored as SSM SecureString under /urbanmove/<owner>/<env>/<name>. Values also end up in the (private) state bucket."
  type        = map(string)
  sensitive   = true
}

variable "cors_allow_origins" {
  description = "Origins of the frontend apps allowed by the API's CORS (e.g. http://localhost:4321)."
  type        = list(string)
}

variable "api_throttling" {
  description = "Stage-wide API throttling (requests per second and burst)."
  type = object({
    rate_limit  = number
    burst_limit = number
  })
}

variable "bus_archive_retention_days" {
  description = "Days the event bus archive keeps events for replay; 0 disables it."
  type        = number
}

variable "alarm_email" {
  description = "Email subscribed to the alarms topic (DLQ alarms). Null subscribes nobody."
  type        = string
  nullable    = true
}
