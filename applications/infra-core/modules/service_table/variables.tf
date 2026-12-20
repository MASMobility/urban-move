variable "context" {
  description = "What infra-core shares with every component: the outputs of modules/shared_context."
  type = object({
    name_prefix        = string
    execution_role_arn = string
    event_bus_arn      = string
    alarms_topic_arn   = string
  })
}

variable "service" {
  description = "Service that owns the table. It names the table and signs its events (urbanmove.<service>)."
  type        = string
}

variable "hash_key" {
  description = "Partition key."
  type        = string
}

variable "attributes" {
  description = "Every key attribute used by the table or its indexes: name => type (S, N or B)."
  type        = map(string)
}

variable "indexes" {
  description = "Global secondary indexes."
  type = list(object({
    name     = string
    hash_key = string
  }))
  default = []
}

variable "tags" {
  description = "Extra tags."
  type        = map(string)
  default     = {}
}
