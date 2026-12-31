variable "name" {
  description = "Full function name, already prefixed (e.g. urbanmove-dev-reservations-create)."
  type        = string
}

variable "handler" {
  description = "Java handler, as in applications/backend/functions.json (package.Class::method)."
  type        = string
}

variable "package_file" {
  description = "Path to the deployable jar/zip (applications/backend/<services, data-lake or data-marts>/<module>/target/...)."
  type        = string
}

variable "package_s3" {
  description = "Where package_file is already uploaded. Null uploads it with the function, which AWS allows up to 50 MB and AWS Emulator rejects from 20 MB."
  type = object({
    bucket = string
    key    = string
  })
  default = null
}

variable "runtime" {
  description = "Lambda runtime."
  type        = string
  default     = "java21"
}

variable "memory_mb" {
  description = "Memory size (memoryMb in functions.json)."
  type        = number
  default     = 512
}

variable "timeout_seconds" {
  description = "Timeout (timeoutSeconds in functions.json). Keep under 30 s behind API Gateway."
  type        = number
  default     = 15
}

variable "reserved_concurrency" {
  description = "Reserved concurrency (reservedConcurrency in functions.json); -1 means unreserved."
  type        = number
  default     = -1
}

variable "environment" {
  description = "Environment variables. Never put secrets here: pass their SSM parameter names instead."
  type        = map(string)
  default     = {}
}

variable "role_arn" {
  description = "Existing execution role (LabRole in AWS Academy). When null, the module creates a least-privilege role from policy_statements."
  type        = string
  default     = null
}

variable "policy_statements" {
  description = "Extra IAM statements for the created role (what `uses`/`publishes` in functions.json translate to). Ignored when role_arn is set."
  type = list(object({
    actions   = list(string)
    resources = list(string)
    conditions = optional(list(object({
      test     = string
      variable = string
      values   = list(string)
    })), [])
  }))
  default = []
}

variable "network" {
  description = "Private network the function runs in, for the databases that can only be reached from inside a VPC. Null runs it outside any VPC."
  type = object({
    subnet_ids         = list(string)
    security_group_ids = list(string)
  })
  default = null
}

variable "snap_start" {
  description = "Enable SnapStart to cut Java cold starts. Turn it off where it is not available."
  type        = bool
  default     = false
}

variable "log_retention_days" {
  description = "CloudWatch log retention."
  type        = number
  default     = 7
}

variable "tags" {
  description = "Extra tags (provider default_tags already add Project/Owner/Environment)."
  type        = map(string)
  default     = {}
}

variable "log_archive" {
  description = "Firehose that copies every log line of the function to the data lake for audit (firehose_arn), and the role CloudWatch Logs assumes to write to it (role_arn). Null keeps the logs in CloudWatch only."
  type = object({
    firehose_arn = string
    role_arn     = string
  })
  default = null
}
