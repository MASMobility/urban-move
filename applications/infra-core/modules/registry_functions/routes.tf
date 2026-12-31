locals {
  registered_routes = { for f in local.registry : f.name => f if f.trigger.type == "http" }

  public_routes = toset([for name, f in local.registered_routes : name if join(",", f.auth) == "public"])

  route_access = { for name, f in local.registered_routes : name => {
    authorization_type = contains(local.public_routes, name) ? "NONE" : "JWT"
    authorizer_id      = contains(local.public_routes, name) ? null : var.context.jwt_authorizer_id
    allowed_roles      = contains(local.public_routes, name) ? [] : f.auth
  } }
}
