terraform {
  # 1.10+ for S3 native state locking (use_lockfile), used by the environments.
  required_version = ">= 1.10.0"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.80"
    }
  }

  # The bootstrap keeps its own state local on purpose: it creates the bucket
  # the other stacks use, so it cannot store its state there.
}
