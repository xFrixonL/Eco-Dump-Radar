variable "aws_region" {
  description = "AWS region for Eco-Dump Radar QA environment"
  type        = string
  default     = "us-east-1"
}

variable "environment" {
  description = "Environment name"
  type        = string
  default     = "qa"
}

variable "hub_vpc_cidr" {
  description = "CIDR block for QA Hub VPC"
  type        = string
  default     = "10.0.0.0/16"
}

variable "spoke1_vpc_cidr" {
  description = "CIDR block for QA Spoke 1 VPC"
  type        = string
  default     = "10.1.0.0/16"
}