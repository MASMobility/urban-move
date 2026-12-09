variable "owner" {
  description = "Short handle of the person deploying (e.g. sergio). Goes into every resource name so people do not collide in a shared account (ADR-0002)."
  type        = string

  validation {
    condition     = can(regex("^[a-z0-9-]{2,16}$", var.owner))
    error_message = "owner must be 2-16 lowercase letters, digits or hyphens."
  }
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

variable "force_destroy" {
  description = "Allow deleting the state bucket with objects inside. Useful to clean up before an Academy lab ends."
  type        = bool
  default     = true
}
