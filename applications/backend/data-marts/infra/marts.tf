locals {
  dynamodb_tables = {
    bookings-mart = {
      hash_key   = "reservationId"
      range_key  = null
      attributes = { reservationId = "S", userId = "S", reservedAt = "S" }
      indexes    = [{ name = "by-user", hash_key = "userId", range_key = "reservedAt" }]
    }
    bookings-totals-mart = {
      hash_key   = "day"
      range_key  = "zoneId"
      attributes = { day = "S", zoneId = "S" }
      indexes    = []
    }
    demand-mart = {
      hash_key   = "zoneId"
      range_key  = "hour"
      attributes = { zoneId = "S", hour = "S", day = "S" }
      indexes    = [{ name = "by-day", hash_key = "day", range_key = "hour" }]
    }
    zones-mart = {
      hash_key   = "zoneId"
      range_key  = null
      attributes = { zoneId = "S", kind = "S" }
      indexes    = [{ name = "by-kind", hash_key = "kind", range_key = "zoneId" }]
    }
  }
}

module "dynamodb_table" {
  source   = "../../../infra-core/modules/dynamodb_table"
  for_each = local.dynamodb_tables

  name                     = "${module.context.name_prefix}-${each.key}"
  hash_key                 = each.value.hash_key
  range_key                = each.value.range_key
  attributes               = each.value.attributes
  global_secondary_indexes = each.value.indexes
  point_in_time_recovery   = false
  tags                     = local.tags
}

module "network" {
  source = "./modules/private_network"

  name = "${module.context.name_prefix}-marts"
  tags = local.tags
}

module "aurora" {
  source = "./modules/aurora_serverless"

  name       = "${module.context.name_prefix}-marts"
  vpc_id     = module.network.vpc_id
  subnet_ids = module.network.subnet_ids
  tags       = local.tags
}

module "neptune" {
  source = "./modules/neptune_serverless"

  name                     = "${module.context.name_prefix}-rides"
  vpc_id                   = module.network.vpc_id
  subnet_ids               = module.network.subnet_ids
  client_security_group_id = module.network.functions_security_group_id
  tags                     = local.tags
}

module "orders" {
  source = "./modules/orders_bucket"

  bucket_name   = "${module.context.name_prefix}-orders-${module.context.account_id}"
  database_name = replace("${module.context.name_prefix}_orders", "-", "_")
  force_destroy = true
  https_only    = var.target == "aws"
  tags          = local.tags
}
