variable "owner" {
  description = "Short handle of the person deploying, for the Owner tag of every resource (ADR-0001)."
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
