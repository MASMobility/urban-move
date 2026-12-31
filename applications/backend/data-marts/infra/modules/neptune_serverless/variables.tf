variable "name" {
  description = "Cluster name, already prefixed (e.g. urbanmove-dev-rides)."
  type        = string
}

variable "vpc_id" {
  description = "Private network of the cluster."
  type        = string
}

variable "subnet_ids" {
  description = "Subnets of that network, in at least two availability zones."
  type        = list(string)
}

variable "client_security_group_id" {
  description = "Security group of the Lambdas that may call it."
  type        = string
}

variable "engine_version" {
  description = "Neptune version."
  type        = string
  default     = "1.4.8.0"
}

variable "port" {
  description = "Port of the cluster."
  type        = number
  default     = 8182
}

variable "max_capacity" {
  description = "Largest size it can grow to, in Neptune capacity units (2.5 is the minimum that AWS allows)."
  type        = number
  default     = 2.5
}

variable "tags" {
  description = "Extra tags."
  type        = map(string)
  default     = {}
}
