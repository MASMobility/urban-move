variable "name" {
  description = "Name of the queue, which also names the role of the route."
  type        = string
}

variable "api_id" {
  description = "HTTP API that gets the route."
  type        = string
}

variable "route_key" {
  description = "Method and path, such as POST /telemetry/readings."
  type        = string
}

variable "authorizer_id" {
  description = "Lambda authorizer that every request must pass. It is required: without it anybody could fill the queue."
  type        = string
}

variable "queue_url" {
  description = "Queue that receives the body of each request, exactly as it arrives."
  type        = string
}

variable "queue_arn" {
  description = "ARN of the same queue, for the permission to send to it."
  type        = string
}

variable "role_arn" {
  description = "Existing role that API Gateway uses (LabRole in AWS Academy). Null creates one that can only send to this queue."
  type        = string
  default     = null
}

variable "tags" {
  description = "Extra tags."
  type        = map(string)
  default     = {}
}
