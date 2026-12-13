provider "aws" {
  region = var.region

  skip_credentials_validation = var.target == "emulator"
  skip_requesting_account_id  = var.target == "emulator"
  s3_use_path_style           = var.target == "emulator"

  default_tags {
    tags = local.tags
  }
}
