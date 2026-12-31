variable "name" {
  description = "Cluster name, already prefixed (e.g. urbanmove-dev-marts)."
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

variable "database_name" {
  description = "Database created with the cluster. Each mart has its own schema inside it, created by its builder."
  type        = string
  default     = "marts"
}

variable "engine_version" {
  description = "Aurora PostgreSQL version. Pausing at 0 capacity needs 13.15, 14.12, 15.7, 16.3, 17.4 or later."
  type        = string
  default     = "17.7"
}

variable "max_capacity" {
  description = "Largest size it can grow to, in Aurora capacity units (about 2 GB of memory each)."
  type        = number
  default     = 1
}

variable "seconds_until_pause" {
  description = "Time without queries before it pauses and stops costing (300 is the minimum)."
  type        = number
  default     = 300
}

variable "tags" {
  description = "Extra tags."
  type        = map(string)
  default     = {}
}
