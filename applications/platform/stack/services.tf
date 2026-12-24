locals {
  functions = jsondecode(file("${path.module}/../../functions.json")).functions

  platform = {
    name_prefix        = local.name_prefix
    event_bus_name     = module.bus.name
    event_bus_arn      = module.bus.arn
    role_arn           = local.execution_role_arn
    alarm_topic_arn    = aws_sns_topic.alarms.arn
    log_retention_days = var.log_retention_days
    snap_start         = var.snap_start
    artifacts_dir      = "${path.module}/../.."
    functions          = local.functions
    tags               = var.tags
  }

  services_with_own_folder = ["reservations", "maintenance-orders", "relocation-orders"]
  services_wired_apart     = ["data-platform"]

  services_without_own_folder = toset([
    for f in local.functions : f.service
    if !contains(concat(local.services_with_own_folder, local.services_wired_apart), f.service)
  ])
}

module "reservations" {
  source   = "../../reservations/infrastructure"
  platform = local.platform
}

module "maintenance_orders" {
  source   = "../../maintenance-orders/infrastructure"
  platform = local.platform
}

module "relocation_orders" {
  source   = "../../relocation-orders/infrastructure"
  platform = local.platform
}

module "microservice" {
  source   = "../modules/microservice"
  for_each = local.services_without_own_folder

  name     = each.key
  platform = local.platform
}

locals {
  owned_services = {
    reservations         = module.reservations
    "maintenance-orders" = module.maintenance_orders
    "relocation-orders"  = module.relocation_orders
  }
}
