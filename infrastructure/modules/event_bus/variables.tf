variable "name" {
  description = "Full bus name, already prefixed (e.g. urbanmove-<owner>-dev-bus)."
  type        = string
}

variable "archive_retention_days" {
  description = "Days the archive keeps every event for replay; 0 disables the archive."
  type        = number
  default     = 7

  validation {
    condition     = var.archive_retention_days >= 0
    error_message = "archive_retention_days must be 0 or more."
  }
}

variable "tags" {
  description = "Extra tags."
  type        = map(string)
  default     = {}
}
