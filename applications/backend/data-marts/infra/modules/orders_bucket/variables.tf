variable "bucket_name" {
  description = "Bucket name. It includes the account id, because bucket names are unique across AWS."
  type        = string
}

variable "database_name" {
  description = "Glue database of the tables over the bucket."
  type        = string
}

variable "force_destroy" {
  description = "Let destroy delete the bucket with its files. They can be built again from the data lake."
  type        = bool
  default     = false
}

variable "https_only" {
  description = "Reject calls without HTTPS."
  type        = bool
  default     = true
}

variable "tags" {
  description = "Extra tags."
  type        = map(string)
  default     = {}
}
