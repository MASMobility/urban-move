variable "owner" {
  description = "Short handle of the person deploying. Prefixes every resource name (ADR-0001)."
  type        = string
}

variable "region" {
  description = "AWS region. AWS Academy Learner Lab only allows us-east-1 and us-west-2."
  type        = string
  default     = "us-east-1"
}

variable "target" {
  description = "Where to deploy: aws (Academy or real) or emulator (AWS Emulator, ADR-0001)."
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

variable "secrets" {
  description = "Secrets stored as SSM SecureString under /urbanmove/<owner>/<env>/<name>. Pass them with TF_VAR_secrets or a git-ignored terraform.tfvars, never in the repo. Values also end up in the (private) state bucket."
  type        = map(string)
  default     = {}
  sensitive   = true
}

variable "alarm_email" {
  description = "Email subscribed to the alarms topic (DLQ alarms). Null subscribes nobody; set it in the git-ignored terraform.tfvars."
  type        = string
  default     = null
}
