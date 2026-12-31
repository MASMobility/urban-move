data "aws_caller_identity" "current" {}

data "aws_region" "current" {}

resource "aws_neptune_subnet_group" "this" {
  name       = var.name
  subnet_ids = var.subnet_ids
  tags       = var.tags
}

resource "aws_security_group" "this" {
  name        = "${var.name}-neptune"
  description = "Neptune of the Rides mart."
  vpc_id      = var.vpc_id
  tags        = var.tags
}

resource "aws_vpc_security_group_ingress_rule" "clients" {
  security_group_id            = aws_security_group.this.id
  description                  = "The Lambdas that read or write the graph."
  referenced_security_group_id = var.client_security_group_id
  ip_protocol                  = "tcp"
  from_port                    = var.port
  to_port                      = var.port
  tags                         = var.tags
}

resource "aws_neptune_cluster" "this" {
  cluster_identifier                   = var.name
  engine                               = "neptune"
  engine_version                       = var.engine_version
  port                                 = var.port
  neptune_cluster_parameter_group_name = "default.neptune1.4"
  iam_database_authentication_enabled  = true
  storage_encrypted                    = true
  neptune_subnet_group_name            = aws_neptune_subnet_group.this.name
  vpc_security_group_ids               = [aws_security_group.this.id]
  backup_retention_period              = 1
  skip_final_snapshot                  = true
  apply_immediately                    = true
  tags                                 = var.tags

  serverless_v2_scaling_configuration {
    min_capacity = 1
    max_capacity = var.max_capacity
  }
}

resource "aws_neptune_cluster_instance" "writer" {
  identifier                   = "${var.name}-writer"
  cluster_identifier           = aws_neptune_cluster.this.id
  engine                       = "neptune"
  instance_class               = "db.serverless"
  neptune_parameter_group_name = "default.neptune1.4"
  neptune_subnet_group_name    = aws_neptune_subnet_group.this.name
  publicly_accessible          = false
  apply_immediately            = true
  tags                         = var.tags
}
