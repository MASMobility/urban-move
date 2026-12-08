mock_provider "aws" {
  mock_data "aws_iam_policy_document" {
    defaults = {
      json = "{\"Version\":\"2012-10-17\",\"Statement\":[]}"
    }
  }
}

variables {
  name         = "urbanmove-test-dev-fn"
  handler      = "com.urbanmove.Example::handleRequest"
  package_file = "main.tf"
}

run "creates_own_role_when_none_given" {
  command = plan

  variables {
    policy_statements = [{ actions = ["dynamodb:GetItem"], resources = ["arn:aws:dynamodb:us-east-1:000000000000:table/t"] }]
  }

  assert {
    condition     = length(aws_iam_role.this) == 1
    error_message = "A role must be created when role_arn is null."
  }

  assert {
    condition     = aws_cloudwatch_log_group.this.name == "/aws/lambda/urbanmove-test-dev-fn"
    error_message = "Log group name must follow the function name."
  }
}

run "uses_lab_role_when_given" {
  command = plan

  variables {
    role_arn = "arn:aws:iam::000000000000:role/LabRole"
  }

  assert {
    condition     = length(aws_iam_role.this) == 0 && aws_lambda_function.this.role == "arn:aws:iam::000000000000:role/LabRole"
    error_message = "LabRole must be used and no role created."
  }

  assert {
    condition     = aws_lambda_function.this.runtime == "java21" && aws_lambda_function.this.timeout == 15
    error_message = "Defaults must be java21 and 15 s."
  }
}
