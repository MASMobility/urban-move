mock_provider "aws" {
  mock_data "aws_region" {
    defaults = {
      name = "us-east-1"
    }
  }

  mock_data "aws_availability_zones" {
    defaults = {
      names = ["us-east-1a", "us-east-1b", "us-east-1c"]
    }
  }
}

variables {
  name = "urbanmove-dev-marts"
}

run "the_network_is_private_and_reaches_athena" {
  command = apply

  assert {
    condition     = length(distinct(aws_subnet.private[*].availability_zone)) == 2
    error_message = "Aurora and Neptune need two availability zones."
  }

  assert {
    condition     = aws_vpc_security_group_egress_rule.functions_inside_the_network.cidr_ipv4 == "10.20.0.0/24"
    error_message = "The functions may only reach what is inside the network."
  }

  assert {
    condition     = aws_vpc_endpoint.athena.service_name == "com.amazonaws.us-east-1.athena" && aws_vpc_endpoint.athena.private_dns_enabled
    error_message = "The functions must reach Athena without leaving the network."
  }
}
