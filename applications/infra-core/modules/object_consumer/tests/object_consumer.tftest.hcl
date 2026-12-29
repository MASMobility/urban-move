mock_provider "aws" {
  mock_data "aws_iam_policy_document" {
    defaults = {
      json = "{\"Version\":\"2012-10-17\",\"Statement\":[]}"
    }
  }
}

variables {
  function = {
    name         = "urbanmove-test-dev-validate-events"
    handler      = "com.urbanmove.datalake.validate.adapters.in.ValidateEventsHandler::handleRequest"
    package_file = "main.tf"
  }
  queue_name        = "urbanmove-test-dev-validate"
  bucket_arn        = "arn:aws:s3:::urbanmove-test-dev-datalake-000000000000"
  bucket_account_id = "000000000000"
}

run "only_this_bucket_can_write_to_the_queue" {
  command = plan

  assert {
    condition = (
      one(data.aws_iam_policy_document.queue.statement[0].principals).identifiers == toset(["s3.amazonaws.com"]) &&
      data.aws_iam_policy_document.queue.statement[0].actions == toset(["sqs:SendMessage"])
    )
    error_message = "Only S3 may send messages, and nothing else."
  }

  assert {
    condition = { for c in data.aws_iam_policy_document.queue.statement[0].condition : c.variable => one(c.values) } == {
      "aws:SourceArn"     = "arn:aws:s3:::urbanmove-test-dev-datalake-000000000000"
      "aws:SourceAccount" = "000000000000"
    }
    error_message = "Only the given bucket of the given account may send messages."
  }
}
