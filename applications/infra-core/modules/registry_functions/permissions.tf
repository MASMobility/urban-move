locals {
  dynamodb_actions = {
    read      = ["dynamodb:GetItem", "dynamodb:Query", "dynamodb:BatchGetItem"]
    write     = ["dynamodb:PutItem", "dynamodb:UpdateItem", "dynamodb:DeleteItem", "dynamodb:ConditionCheckItem"]
    readwrite = ["dynamodb:GetItem", "dynamodb:Query", "dynamodb:BatchGetItem", "dynamodb:PutItem", "dynamodb:UpdateItem", "dynamodb:DeleteItem", "dynamodb:ConditionCheckItem"]
  }

  s3_object_actions = {
    read      = ["s3:GetObject"]
    write     = ["s3:PutObject", "s3:AbortMultipartUpload"]
    readwrite = ["s3:GetObject", "s3:PutObject", "s3:AbortMultipartUpload", "s3:ListMultipartUploadParts", "s3:DeleteObject"]
  }

  glue_actions = {
    read      = ["glue:GetDatabase", "glue:GetTable", "glue:GetPartition", "glue:GetPartitions"]
    write     = ["glue:GetDatabase", "glue:GetTable", "glue:CreatePartition", "glue:UpdatePartition"]
    readwrite = ["glue:GetDatabase", "glue:GetTable", "glue:GetPartition", "glue:GetPartitions", "glue:CreatePartition", "glue:UpdatePartition"]
  }

  buckets = { for lake in var.data_lake[*] : "datalake" => { name = lake.bucket_name, arn = lake.bucket_arn } }

  uses = { for name, f in local.own_functions : name => {
    tables    = [for u in try(f.uses, []) : u if u.kind == "dynamodb" && contains(keys(var.tables), u.name)]
    buckets   = [for u in try(f.uses, []) : merge({ prefix = "" }, u) if u.kind == "s3"]
    athena    = [for u in try(f.uses, []) : u if u.kind == "athena"]
    functions = [for u in try(f.uses, []) : u if u.kind == "lambda" && contains(keys(local.implemented_functions), u.name)]
  } }

  function_arns = {
    for name in keys(local.implemented_functions) :
    name => "arn:aws:lambda:*:${var.context.account_id}:function:${var.context.name_prefix}-${name}:live"
  }

  environment_from_uses = { for name, uses in local.uses : name => merge(
    { EVENT_BUS_NAME = var.context.event_bus_name },
    { for u in uses.tables : "TABLE_${upper(replace(u.name, "-", "_"))}" => var.tables[u.name].name },
    { for bucket in toset(uses.buckets[*].name) : "BUCKET_${upper(replace(bucket, "-", "_"))}" => local.buckets[bucket].name },
    { for u in uses.functions : "FUNCTION_${upper(replace(u.name, "-", "_"))}" => "${var.context.name_prefix}-${u.name}:live" },
    length(uses.athena) == 0 ? {} : {
      ATHENA_WORKGROUP = var.data_lake.workgroup_name
      LAKE_DATABASE    = var.data_lake.database_name
    }
  ) }

  statements_from_uses = { for name, uses in local.uses : name => concat(
    length(try(local.own_functions[name].publishes, [])) == 0 ? [] : [{
      actions    = ["events:PutEvents"]
      resources  = [var.context.event_bus_arn]
      conditions = []
    }],
    [for u in uses.tables : {
      actions    = local.dynamodb_actions[u.access]
      resources  = [var.tables[u.name].arn, var.tables[u.name].index_arns]
      conditions = []
    }],
    [for u in uses.buckets : {
      actions    = local.s3_object_actions[u.access]
      resources  = ["${local.buckets[u.name].arn}/${u.prefix}*"]
      conditions = []
    }],
    [for u in uses.buckets : {
      actions    = ["s3:ListBucket"]
      resources  = [local.buckets[u.name].arn]
      conditions = [{ test = "StringLike", variable = "s3:prefix", values = ["${u.prefix}*"] }]
    } if u.access != "write"],
    [for u in uses.athena : {
      actions    = local.glue_actions[u.access]
      resources  = var.data_lake.catalog_arns
      conditions = []
    }],
    [for s in local.run_athena_queries : s if length(uses.athena) > 0],
    [for u in uses.functions : {
      actions    = ["lambda:InvokeFunction"]
      resources  = [local.function_arns[u.name]]
      conditions = []
    }],
  ) }

  run_athena_queries = var.data_lake == null ? [] : [
    {
      actions    = ["athena:StartQueryExecution", "athena:GetQueryExecution", "athena:GetQueryResults"]
      resources  = [var.data_lake.workgroup_arn]
      conditions = []
    },
    {
      actions    = ["s3:GetObject", "s3:PutObject", "s3:AbortMultipartUpload", "s3:ListMultipartUploadParts"]
      resources  = ["${var.data_lake.bucket_arn}/${var.data_lake.athena_results_prefix}*"]
      conditions = []
    },
    {
      actions    = ["s3:GetBucketLocation"]
      resources  = [var.data_lake.bucket_arn]
      conditions = []
    },
    {
      actions    = ["s3:ListBucket"]
      resources  = [var.data_lake.bucket_arn]
      conditions = [{ test = "StringLike", variable = "s3:prefix", values = ["${var.data_lake.athena_results_prefix}*"] }]
    },
    {
      actions    = ["glue:GetDatabase"]
      resources  = var.data_lake.default_database_arns
      conditions = []
    },
  ]
}
