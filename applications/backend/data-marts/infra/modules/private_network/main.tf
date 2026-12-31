locals {
  availability_zones = slice(data.aws_availability_zones.available.names, 0, 2)
  https              = 443
}

data "aws_region" "current" {}

data "aws_availability_zones" "available" {
  state = "available"
}

resource "aws_vpc" "this" {
  cidr_block           = var.cidr_block
  enable_dns_support   = true
  enable_dns_hostnames = true
  tags                 = merge(var.tags, { Name = var.name })
}

resource "aws_default_security_group" "closed" {
  vpc_id = aws_vpc.this.id
  tags   = merge(var.tags, { Name = "${var.name}-default-closed" })
}

resource "aws_subnet" "private" {
  count = length(local.availability_zones)

  vpc_id            = aws_vpc.this.id
  availability_zone = local.availability_zones[count.index]
  cidr_block        = cidrsubnet(var.cidr_block, 2, count.index)
  tags              = merge(var.tags, { Name = "${var.name}-private-${count.index + 1}" })
}

resource "aws_security_group" "functions" {
  name        = "${var.name}-functions"
  description = "Lambdas of the marts that need this network."
  vpc_id      = aws_vpc.this.id
  tags        = var.tags
}

resource "aws_vpc_security_group_egress_rule" "functions_inside_the_network" {
  security_group_id = aws_security_group.functions.id
  description       = "Only to what is inside this network."
  cidr_ipv4         = aws_vpc.this.cidr_block
  ip_protocol       = "tcp"
  from_port         = 0
  to_port           = 65535
  tags              = var.tags
}

resource "aws_security_group" "athena" {
  name        = "${var.name}-athena"
  description = "Private door to Athena."
  vpc_id      = aws_vpc.this.id
  tags        = var.tags
}

resource "aws_vpc_security_group_ingress_rule" "athena_from_functions" {
  security_group_id            = aws_security_group.athena.id
  description                  = "The Lambdas of this network."
  referenced_security_group_id = aws_security_group.functions.id
  ip_protocol                  = "tcp"
  from_port                    = local.https
  to_port                      = local.https
  tags                         = var.tags
}

resource "aws_vpc_endpoint" "athena" {
  vpc_id              = aws_vpc.this.id
  service_name        = "com.amazonaws.${data.aws_region.current.name}.athena"
  vpc_endpoint_type   = "Interface"
  subnet_ids          = [aws_subnet.private[0].id]
  security_group_ids  = [aws_security_group.athena.id]
  private_dns_enabled = true
  tags                = merge(var.tags, { Name = "${var.name}-athena" })
}
