locals {
  dynamodb_actions = {
    read      = ["dynamodb:GetItem", "dynamodb:Query", "dynamodb:BatchGetItem"]
    write     = ["dynamodb:PutItem", "dynamodb:BatchWriteItem", "dynamodb:UpdateItem", "dynamodb:DeleteItem", "dynamodb:ConditionCheckItem"]
    readwrite = ["dynamodb:GetItem", "dynamodb:Query", "dynamodb:BatchGetItem", "dynamodb:PutItem", "dynamodb:BatchWriteItem", "dynamodb:UpdateItem", "dynamodb:DeleteItem", "dynamodb:ConditionCheckItem"]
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

  aurora_actions = {
    read      = ["rds-data:ExecuteStatement"]
    write     = ["rds-data:ExecuteStatement", "rds-data:BatchExecuteStatement", "rds-data:BeginTransaction", "rds-data:CommitTransaction", "rds-data:RollbackTransaction"]
    readwrite = ["rds-data:ExecuteStatement", "rds-data:BatchExecuteStatement", "rds-data:BeginTransaction", "rds-data:CommitTransaction", "rds-data:RollbackTransaction"]
  }

  neptune_actions = {
    read      = ["neptune-db:ReadDataViaQuery"]
    write     = ["neptune-db:WriteDataViaQuery", "neptune-db:DeleteDataViaQuery"]
    readwrite = ["neptune-db:ReadDataViaQuery", "neptune-db:WriteDataViaQuery", "neptune-db:DeleteDataViaQuery"]
  }

  lake_tables = ["curated-events", "curated-telemetry"]

  buckets = merge(
    { for lake in var.data_lake[*] : "datalake" => { name = lake.bucket_name, arn = lake.bucket_arn } },
    { for orders in var.orders[*] : "orders" => { name = orders.bucket_name, arn = orders.bucket_arn } },
  )

  uses = { for name, f in local.own_functions : name => {
    tables    = [for u in try(f.uses, []) : u if u.kind == "dynamodb" && contains(keys(var.tables), u.name)]
    buckets   = [for u in try(f.uses, []) : merge({ prefix = "" }, u) if u.kind == "s3"]
    athena    = [for u in try(f.uses, []) : u if u.kind == "athena"]
    lake      = [for u in try(f.uses, []) : u if u.kind == "athena" && contains(local.lake_tables, u.name)]
    orders    = [for u in try(f.uses, []) : u if u.kind == "athena" && !contains(local.lake_tables, u.name)]
    aurora    = [for u in try(f.uses, []) : u if u.kind == "aurora"]
    neptune   = [for u in try(f.uses, []) : u if u.kind == "neptune"]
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
    length(uses.athena) == 0 ? {} : { ATHENA_WORKGROUP = var.data_lake.workgroup_name },
    length(uses.lake) == 0 ? {} : { LAKE_DATABASE = var.data_lake.database_name },
    length(uses.orders) == 0 ? {} : { ORDERS_DATABASE = var.orders.database_name },
    length(uses.aurora) == 0 ? {} : {
      AURORA_CLUSTER_ARN = var.aurora.cluster_arn
      AURORA_SECRET_ARN  = var.aurora.secret_arn
      AURORA_DATABASE    = var.aurora.database_name
    },
    length(uses.neptune) == 0 ? {} : { NEPTUNE_ENDPOINT = var.neptune.endpoint },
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
    [for u in uses.lake : {
      actions    = local.glue_actions[u.access]
      resources  = var.data_lake.catalog_arns
      conditions = []
    }],
    [for u in uses.orders : {
      actions    = local.glue_actions[u.access]
      resources  = var.orders.catalog_arns
      conditions = []
    }],
    [for orders in var.orders[*] : {
      actions    = ["s3:GetBucketLocation"]
      resources  = [orders.bucket_arn]
      conditions = []
    } if length(uses.orders) > 0],
    [for u in uses.aurora : {
      actions    = local.aurora_actions[u.access]
      resources  = [var.aurora.cluster_arn]
      conditions = []
    }],
    [for aurora in var.aurora[*] : {
      actions    = ["secretsmanager:GetSecretValue"]
      resources  = [aurora.secret_arn]
      conditions = []
    } if length(uses.aurora) > 0],
    [for u in uses.neptune : {
      actions    = local.neptune_actions[u.access]
      resources  = [var.neptune.data_arn]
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
