variable "name" {
  type = string
}
variable "vpc_id" {
  type = string
}
variable "private_subnet_ids" {
  type = list(string)
}
variable "task_security_group_id" {
  type = string
}
variable "instance_class" {
  type = string
}
variable "multi_az" {
  type = bool
}
variable "deletion_protection" {
  type = bool
}
variable "backup_retention_days" {
  type = number
}

resource "aws_security_group" "database" {
  name        = "${var.name}-database"
  description = "PostgreSQL from application tasks only"
  vpc_id      = var.vpc_id
  ingress {
    from_port       = 5432
    to_port         = 5432
    protocol        = "tcp"
    security_groups = [var.task_security_group_id]
  }
  tags = { Name = "${var.name}-database" }
}

resource "aws_db_subnet_group" "this" {
  name       = var.name
  subnet_ids = var.private_subnet_ids
}

resource "aws_db_instance" "this" {
  identifier                  = var.name
  engine                      = "postgres"
  instance_class              = var.instance_class
  allocated_storage           = 20
  max_allocated_storage       = 100
  storage_encrypted           = true
  storage_type                = "gp3"
  db_name                     = "jobtracker"
  username                    = "jobtracker"
  manage_master_user_password = true
  db_subnet_group_name        = aws_db_subnet_group.this.name
  vpc_security_group_ids      = [aws_security_group.database.id]
  publicly_accessible         = false
  backup_retention_period     = var.backup_retention_days
  multi_az                    = var.multi_az
  deletion_protection         = var.deletion_protection
  skip_final_snapshot         = false
  final_snapshot_identifier   = "${var.name}-final"
  auto_minor_version_upgrade  = true
}

output "address" {
  value = aws_db_instance.this.address
}
output "password_secret_arn" {
  value = aws_db_instance.this.master_user_secret[0].secret_arn
}
