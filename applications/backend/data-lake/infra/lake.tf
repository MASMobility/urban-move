locals {
  lake_writer = "ingest-events"
}

module "lake" {
  source = "./modules/data_lake"

  bucket_name    = "${module.context.name_prefix}-datalake-${module.context.account_id}"
  database_name  = replace("${module.context.name_prefix}_lake", "-", "_")
  workgroup_name = "${module.context.name_prefix}-lake"
  event_types    = module.functions.registered[local.lake_writer].consumes
  first_day      = "2026-12-01"
  force_destroy  = true
  https_only     = var.target == "aws"
  tags           = local.tags
}

resource "aws_s3_bucket_notification" "lake" {
  bucket = module.lake.bucket_name

  dynamic "queue" {
    for_each = module.functions.object_queues

    content {
      id            = queue.key
      queue_arn     = queue.value.queue_arn
      events        = ["s3:ObjectCreated:*"]
      filter_prefix = queue.value.prefix
    }
  }
}
