data "aws_iam_policy_document" "assume" {
  count = var.role_arn == null ? 1 : 0

  statement {
    actions = ["sts:AssumeRole"]

    principals {
      type        = "Service"
      identifiers = ["events.amazonaws.com"]
    }
  }
}

data "aws_iam_policy_document" "publish" {
  count = var.role_arn == null ? 1 : 0

  statement {
    actions   = ["appsync:GraphQL"]
    resources = ["${aws_appsync_graphql_api.this.arn}/types/Mutation/fields/publishVehicleActivity"]
  }
}

resource "aws_iam_role" "publisher" {
  count = var.role_arn == null ? 1 : 0

  name               = "${var.name}-publisher"
  assume_role_policy = data.aws_iam_policy_document.assume[0].json
  tags               = var.tags
}

resource "aws_iam_role_policy" "publisher" {
  count = var.role_arn == null ? 1 : 0

  name   = "publish"
  role   = aws_iam_role.publisher[0].id
  policy = data.aws_iam_policy_document.publish[0].json
}
