variable "bucket_name" {
  description = "Bucket name. It must be unique in all of AWS, so it carries the account id."
  type        = string
}

variable "database_name" {
  description = "Glue database with the tables of the lake."
  type        = string

  validation {
    condition     = can(regex("^[a-z0-9_]+$", var.database_name))
    error_message = "database_name may only have lowercase letters, digits and underscores: Athena needs quotes for anything else."
  }
}

variable "workgroup_name" {
  description = "Athena workgroup every query of the lake runs in."
  type        = string
}

variable "event_types" {
  description = "Event types of trusted/. Athena looks for one folder of each per day, so a type that is not here is never read."
  type        = list(string)
}

variable "first_day" {
  description = "First day with events (yyyy-MM-dd). Athena does not look for folders before it."
  type        = string

  validation {
    condition     = can(formatdate("YYYY-MM-DD", "${var.first_day}T00:00:00Z"))
    error_message = "first_day must be a date such as 2026-12-01."
  }
}

variable "max_gigabytes_per_query" {
  description = "Athena cancels a query that reads more than this, so a wrong query fails instead of costing money."
  type        = number
  default     = 1
}

variable "athena_results_retention_days" {
  description = "Days that the results of the queries are kept."
  type        = number
  default     = 7
}

variable "replaced_files_retention_days" {
  description = "Days that a deleted or overwritten file can still be recovered."
  type        = number
  default     = 7
}

variable "https_only" {
  description = "Deny requests without HTTPS. Turn it off only on AWS Emulator, where Athena reaches S3 without HTTPS and would be denied."
  type        = bool
  default     = true
}

variable "force_destroy" {
  description = "Let terraform destroy delete the bucket with all its events. Only for environments that are created and destroyed on demand."
  type        = bool
  default     = false
}

variable "tags" {
  description = "Extra tags."
  type        = map(string)
  default     = {}
}
