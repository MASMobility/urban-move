provider "aws" {
  region = var.region

  skip_credentials_validation = var.target == "emulator"
  s3_use_path_style           = var.target == "emulator"

  default_tags {
    tags = local.tags
  }
}
