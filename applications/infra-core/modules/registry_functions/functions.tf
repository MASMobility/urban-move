locals {
  backend = "${path.module}/../../../backend"

  implemented_functions = {
    for f in jsondecode(file("${local.backend}/functions.json")).functions :
    f.name => f if try(f.status, "implemented") == "implemented"
  }

  own_functions = { for name, f in local.implemented_functions : name => f if startswith(f.entry, "${var.folder}/") }

  functions = { for name, f in local.own_functions : name => {
    name                 = "${var.context.name_prefix}-${name}"
    handler              = f.handler
    package_file         = local.package_files[local.packages[name]]
    package_s3           = { bucket = var.context.packages_bucket, key = aws_s3_object.package[local.packages[name]].key }
    memory_mb            = try(f.memoryMb, 512)
    timeout_seconds      = try(f.timeoutSeconds, 15)
    reserved_concurrency = try(f.reservedConcurrency, -1)
    snap_start           = var.snap_start
    environment          = merge(local.environment_from_uses[name], lookup(var.settings, name, {}))
    policy_statements    = local.statements_from_uses[name]
    network              = length(local.uses[name].neptune) == 0 ? null : var.neptune.network
  } }
}
