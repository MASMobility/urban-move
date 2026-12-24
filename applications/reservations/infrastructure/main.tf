module "microservice" {
  source = "../../platform/modules/microservice"

  name     = "reservations"
  platform = var.platform
  table = {
    hash_key   = "vehicleId"
    attributes = { vehicleId = "S", userId = "S" }
    indexes    = [{ name = "by-user", hash_key = "userId" }]
  }
}
