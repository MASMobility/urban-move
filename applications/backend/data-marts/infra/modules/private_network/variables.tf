variable "name" {
  description = "Prefix of the names of the network (e.g. urbanmove-dev-marts)."
  type        = string
}

variable "cidr_block" {
  description = "Addresses of the network. It is connected to nothing, so it cannot clash with another one."
  type        = string
  default     = "10.20.0.0/24"
}

variable "tags" {
  description = "Extra tags."
  type        = map(string)
  default     = {}
}
