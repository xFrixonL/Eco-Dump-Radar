variable "aws_region" {
  description = "AWS region for Eco-Dump Radar QA environment"
  type        = string
  default     = "us-east-1"
}

variable "environment" {
  description = "Environment name"
  type        = string
  default     = "prod"
}

variable "hub_vpc_cidr" {
  description = "CIDR block for QA Hub VPC"
  type        = string
  default     = "10.2.0.0/16"
}

variable "spoke1_vpc_cidr" {
  description = "CIDR block for QA Spoke 1 VPC"
  type        = string
  default     = "10.3.0.0/16"
}

variable "hub_key_name" {
  description = "EC2 Key Pair name in Hub account"
  type        = string
  default     = "edr-prod-hub-key"
}

variable "spoke1_key_name" {
  description = "EC2 Key Pair name in Spoke 1 account"
  type        = string
  default     = "edr-prod-spoke1-key"
}

variable "rds_instance_class" {
  description = "Cost-optimized RDS instance class"
  type        = string
  default     = "db.t3.micro"
}

variable "rds_master_username" {
  description = "Master username for the Spoke 1 RDS instance"
  type        = string
  default     = "edr_admin"
}

variable "rds_master_password" {
  description = "Master password for the Spoke 1 RDS instance"
  type        = string
  sensitive   = true
}