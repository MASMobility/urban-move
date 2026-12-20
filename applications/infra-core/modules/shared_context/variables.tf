variable "owner" {
  description = "Short handle of the person deploying, the same one used to deploy infra-core."
  type        = string
}

variable "environment" {
  description = "Environment name, the same one used to deploy infra-core."
  type        = string
}
