mock_provider "aws" {
  mock_resource "aws_neptune_cluster" {
    defaults = {
      port = 8182
    }
  }
}

variables {
  name                     = "urbanmove-dev-rides"
  vpc_id                   = "vpc-1"
  subnet_ids               = ["subnet-1", "subnet-2"]
  client_security_group_id = "sg-functions"
}

run "only_the_functions_of_the_network_can_call_it" {
  command = apply

  assert {
    condition     = aws_vpc_security_group_ingress_rule.clients.referenced_security_group_id == "sg-functions" && aws_vpc_security_group_ingress_rule.clients.from_port == 8182
    error_message = "Neptune must accept only its clients, and only on its port."
  }

  assert {
    condition     = !aws_neptune_cluster_instance.writer.publicly_accessible && aws_neptune_cluster.this.iam_database_authentication_enabled
    error_message = "Neptune is private and every call is signed with IAM."
  }
}
