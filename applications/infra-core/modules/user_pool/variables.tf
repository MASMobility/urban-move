variable "name" {
  description = "User pool name, e.g. urbanmove-dev-users."
  type        = string
}

variable "tags" {
  description = "Extra tags."
  type        = map(string)
  default     = {}
}

variable "password_policy_minimum_length" {
  description = "Minimum password length."
  type        = number
  default     = 8
}

variable "password_policy_require_lowercase" {
  description = "Require lowercase characters in password."
  type        = bool
  default     = true
}

variable "password_policy_require_uppercase" {
  description = "Require uppercase characters in password."
  type        = bool
  default     = true
}

variable "password_policy_require_numbers" {
  description = "Require numbers in password."
  type        = bool
  default     = true
}

variable "password_policy_require_symbols" {
  description = "Require symbols in password."
  type        = bool
  default     = false
}

variable "access_token_validity" {
  description = "Lifetime of the access token, which the API checks on every request. Unit: seconds, minutes, hours or days."
  type        = object({ value = number, unit = string })
  default     = { value = 15, unit = "minutes" }
}

variable "id_token_validity" {
  description = "Lifetime of the ID token, which tells the client apps who the user is. Unit: seconds, minutes, hours or days."
  type        = object({ value = number, unit = string })
  default     = { value = 15, unit = "minutes" }
}

variable "refresh_token_validity" {
  description = "Lifetime of the refresh token, i.e. how long a session lasts without a new login. Unit: seconds, minutes, hours or days."
  type        = object({ value = number, unit = string })
  default     = { value = 30, unit = "days" }
}

variable "post_confirmation_lambda_arn" {
  description = "Lambda that Cognito calls when an account is confirmed; null for none."
  type        = string
  default     = null
}

variable "pre_token_lambda_arn" {
  description = "Lambda that Cognito calls before it issues a token; null for none."
  type        = string
  default     = null
}
