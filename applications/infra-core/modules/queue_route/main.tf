data "aws_iam_policy_document" "assume" {
  count = var.role_arn == null ? 1 : 0

  statement {
    actions = ["sts:AssumeRole"]

    principals {
      type        = "Service"
      identifiers = ["apigateway.amazonaws.com"]
    }
  }
}

data "aws_iam_policy_document" "send" {
  count = var.role_arn == null ? 1 : 0

  statement {
    sid       = "FillQueue"
    actions   = ["sqs:SendMessage"]
    resources = [var.queue_arn]
  }
}

resource "aws_iam_role" "this" {
  count = var.role_arn == null ? 1 : 0

  name               = "${var.name}-route"
  assume_role_policy = data.aws_iam_policy_document.assume[0].json
  tags               = var.tags
}

resource "aws_iam_role_policy" "this" {
  count = var.role_arn == null ? 1 : 0

  name   = "fill-queue"
  role   = aws_iam_role.this[0].id
  policy = data.aws_iam_policy_document.send[0].json
}

resource "aws_apigatewayv2_integration" "this" {
  api_id                 = var.api_id
  integration_type       = "AWS_PROXY"
  integration_subtype    = "SQS-SendMessage"
  payload_format_version = "1.0"
  credentials_arn        = var.role_arn != null ? var.role_arn : aws_iam_role.this[0].arn

  request_parameters = {
    QueueUrl    = var.queue_url
    MessageBody = "$request.body"
  }

  response_parameters {
    status_code = "200"
    mappings    = { "overwrite:statuscode" = "202" }
  }
}

resource "aws_apigatewayv2_route" "this" {
  api_id             = var.api_id
  route_key          = var.route_key
  target             = "integrations/${aws_apigatewayv2_integration.this.id}"
  authorization_type = "CUSTOM"
  authorizer_id      = var.authorizer_id
}
