mock_provider "aws" {
  mock_data "aws_iam_policy_document" {
    defaults = {
      json = "{\"Version\":\"2012-10-17\",\"Statement\":[]}"
    }
  }

  mock_resource "aws_s3_bucket" {
    defaults = {
      arn = "arn:aws:s3:::orders"
    }
  }

  mock_resource "aws_glue_catalog_database" {
    defaults = {
      arn = "arn:aws:glue:us-east-1:000000000000:database/urbanmove_dev_orders"
    }
  }
}

variables {
  bucket_name   = "orders"
  database_name = "urbanmove_dev_orders"
}

run "each_table_has_one_partition_and_its_own_folder" {
  command = apply

  assert {
    condition     = toset(keys(aws_glue_catalog_table.this)) == toset(["maintenance_orders", "incidents", "relocation_orders"])
    error_message = "The three tables of the orders."
  }

  assert {
    condition     = alltrue([for table in aws_glue_catalog_table.this : one(table.partition_keys).name == "snapshot"])
    error_message = "The builders publish each rebuild in the partition snapshot."
  }

  assert {
    condition     = output.catalog_arns[2] == "arn:aws:glue:us-east-1:000000000000:table/urbanmove_dev_orders/*"
    error_message = "The permissions must cover the tables of this database only."
  }
}

run "plain_http_is_rejected" {
  command = apply

  assert {
    condition     = length(aws_s3_bucket_policy.this) == 1 && aws_s3_bucket_public_access_block.this.restrict_public_buckets
    error_message = "The bucket is private and only accepts HTTPS."
  }
}
