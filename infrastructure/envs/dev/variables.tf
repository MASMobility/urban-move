variable "owner" {
  description = "Short handle of the person deploying (e.g. sergio). Prefixes every resource name (ADR-0002)."
  type        = string

  validation {
    condition     = can(regex("^[a-z0-9-]{2,16}$", var.owner))
    error_message = "owner must be 2-16 lowercase letters, digits or hyphens."
  }
}

variable "environment" {
  description = "Environment name, part of resource names and tags."
  type        = string
  default     = "dev"
}

variable "region" {
  description = "AWS region. AWS Academy Learner Lab only allows us-east-1 and us-west-2."
  type        = string
  default     = "us-east-1"
}

variable "target" {
  description = "Where to deploy: aws (Academy or real) or emulator (AWS Emulator, ADR-0008)."
  type        = string
  default     = "aws"

  validation {
    condition     = contains(["aws", "emulator"], var.target)
    error_message = "target must be aws or emulator."
  }
}

variable "lab_role_name" {
  description = "Existing IAM role every Lambda/Pipe/Scheduler uses. AWS Academy cannot create roles, so it is LabRole there. Set to null on AWS Emulator or real AWS to let modules create their own roles."
  type        = string
  default     = "LabRole"
  nullable    = true
}

variable "log_retention_days" {
  description = "CloudWatch log retention shared by every module."
  type        = number
  default     = 7
}

variable "secrets" {
  description = "Secrets stored as SSM SecureString under /urbanmove/<owner>/<env>/<name>. Pass them with TF_VAR_secrets or a git-ignored terraform.tfvars, never in the repo. Values also end up in the (private) state bucket."
  type        = map(string)
  default     = {}
  sensitive   = true
}

variable "cors_allow_origins" {
  description = "Origins of the frontend apps allowed by the API's CORS (e.g. http://localhost:4321)."
  type        = list(string)
  default     = ["http://localhost:4321"]
}

variable "api_throttling" {
  description = "Stage-wide API throttling (requests per second and burst)."
  type = object({
    rate_limit  = number
    burst_limit = number
  })
  default = {
    rate_limit  = 50
    burst_limit = 100
  }
}

variable "bus_archive_retention_days" {
  description = "Days the event bus archive keeps events for replay; 0 disables it."
  type        = number
  default     = 7
}

variable "alarm_email" {
  description = "Email subscribed to the alarms topic (DLQ alarms). Null subscribes nobody; set it in the git-ignored terraform.tfvars."
  type        = string
  default     = null
}
