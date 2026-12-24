module "microservice" {
  source = "../../platform/modules/microservice"

  name     = "maintenance-orders"
  platform = var.platform
  table = {
    hash_key   = "orderId"
    attributes = { orderId = "S", status = "S" }
    indexes    = [{ name = "by-status", hash_key = "status" }]
  }
}
