locals {
  packages = { for name, f in local.own_functions : name => try(f.service, name) }

  package_folders = {
    for name, f in local.own_functions : local.packages[name] => split("/src/", f.entry)[0]...
  }

  package_files = {
    for package, folders in local.package_folders :
    package => "${local.backend}/${folders[0]}/target/${package}.jar"
  }
}

resource "aws_s3_object" "package" {
  for_each = local.package_files

  bucket = var.context.packages_bucket
  key    = "${each.key}-${filesha256(each.value)}.jar"
  source = each.value
}
