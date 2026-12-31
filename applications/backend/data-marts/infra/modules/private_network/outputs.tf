output "vpc_id" {
  description = "Private network. It has no way in from the internet and no way out."
  value       = aws_vpc.this.id
}

output "subnet_ids" {
  description = "Its two subnets, in two availability zones: Aurora and Neptune ask for at least two."
  value       = aws_subnet.private[*].id
}

output "functions_security_group_id" {
  description = "Security group of the Lambdas of this network."
  value       = aws_security_group.functions.id
}

output "for_functions" {
  description = "What a Lambda needs to run inside this network."
  value = {
    subnet_ids         = aws_subnet.private[*].id
    security_group_ids = [aws_security_group.functions.id]
  }
}
