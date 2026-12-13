# dev environment: the root that wires every UrbanMove stack together.
# Each person deploys it in their own account/session when needed and
# destroys it afterwards (ADR-0002); state lives in their own bucket
# created by ../../bootstrap.

provider "aws" {
  region = var.region

  # AWS Emulator: endpoint comes from AWS_ENDPOINT_URL (https://127.0.0.1:9297, ADR-0008).
  skip_credentials_validation = var.target == "emulator"
  skip_requesting_account_id  = var.target == "emulator"
  s3_use_path_style           = var.target == "emulator"

  default_tags {
    tags = local.tags
  }
}
