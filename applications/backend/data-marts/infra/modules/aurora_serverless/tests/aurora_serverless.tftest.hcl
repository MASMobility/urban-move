mock_provider "aws" {
  mock_resource "aws_rds_cluster" {
    defaults = {
      master_user_secret = [{
        kms_key_id    = "key"
        secret_arn    = "arn:aws:secretsmanager:us-east-1:000000000000:secret:marts"
        secret_status = "active"
      }]
    }
  }
}

variables {
  name       = "urbanmove-dev-marts"
  vpc_id     = "vpc-1"
  subnet_ids = ["subnet-1", "subnet-2"]
}

run "it_costs_nothing_when_nobody_uses_it" {
  command = apply

  assert {
    condition     = aws_rds_cluster.this.serverlessv2_scaling_configuration[0].min_capacity == 0
    error_message = "Aurora must be able to pause."
  }
}

run "it_is_reached_only_through_the_data_api" {
  command = apply

  assert {
    condition     = aws_rds_cluster.this.enable_http_endpoint && !aws_rds_cluster_instance.writer.publicly_accessible
    error_message = "The Data API is the only way in."
  }

  assert {
    condition     = aws_rds_cluster.this.manage_master_user_password && aws_rds_cluster.this.storage_encrypted
    error_message = "AWS keeps the password in a secret, and the data is encrypted."
  }
}
