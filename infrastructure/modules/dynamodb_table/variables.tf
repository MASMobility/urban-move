variable "name" {
  description = "Full table name, already prefixed (e.g. urbanmove-<owner>-dev-reservations)."
  type        = string
}

variable "hash_key" {
  description = "Partition key attribute name."
  type        = string
}

variable "range_key" {
  description = "Sort key attribute name, or null."
  type        = string
  default     = null
}

variable "attributes" {
  description = "Every key attribute used by the table or its indexes: name => type (S, N or B)."
  type        = map(string)

  validation {
    condition     = alltrue([for t in values(var.attributes) : contains(["S", "N", "B"], t)])
    error_message = "Attribute types must be S, N or B."
  }
}

variable "global_secondary_indexes" {
  description = "GSIs, e.g. [{ name = \"by-user\", hash_key = \"userId\" }]."
  type = list(object({
    name               = string
    hash_key           = string
    range_key          = optional(string)
    projection_type    = optional(string, "ALL")
    non_key_attributes = optional(list(string))
  }))
  default = []
}

variable "stream_view_type" {
  description = "Enable DynamoDB Streams with this view (NEW_IMAGE, OLD_IMAGE, NEW_AND_OLD_IMAGES, KEYS_ONLY), e.g. for the outbox Pipe of TF-06; null disables it."
  type        = string
  default     = null

  validation {
    condition     = var.stream_view_type == null || contains(["NEW_IMAGE", "OLD_IMAGE", "NEW_AND_OLD_IMAGES", "KEYS_ONLY"], coalesce(var.stream_view_type, "NEW_IMAGE"))
    error_message = "stream_view_type must be NEW_IMAGE, OLD_IMAGE, NEW_AND_OLD_IMAGES or KEYS_ONLY."
  }
}

variable "ttl_attribute" {
  description = "Attribute holding the expiry epoch (seconds) for TTL, or null."
  type        = string
  default     = null
}

variable "point_in_time_recovery" {
  description = "Continuous backups (PITR)."
  type        = bool
  default     = true
}

variable "deletion_protection" {
  description = "Block deletes. Off by default: dev environments are created and destroyed on demand (ADR-0002)."
  type        = bool
  default     = false
}

variable "tags" {
  description = "Extra tags."
  type        = map(string)
  default     = {}
}
