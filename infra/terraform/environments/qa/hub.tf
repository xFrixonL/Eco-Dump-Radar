data "aws_caller_identity" "hub" {
  provider = aws.hub
}

# 1. Hub VPC
resource "aws_vpc" "hub" {
  provider             = aws.hub
  cidr_block           = var.hub_vpc_cidr
  enable_dns_hostnames = true
  enable_dns_support   = true

  tags = {
    Name        = "edr-${var.environment}-hub-vpc"
    Environment = var.environment
  }
}

resource "aws_internet_gateway" "hub" {
  provider = aws.hub
  vpc_id   = aws_vpc.hub.id

  tags = {
    Name = "edr-${var.environment}-hub-igw"
  }
}

resource "aws_subnet" "hub_public_a" {
  provider                = aws.hub
  vpc_id                  = aws_vpc.hub.id
  cidr_block              = "10.0.1.0/24"
  availability_zone       = "${var.aws_region}a"
  map_public_ip_on_launch = true

  tags = {
    Name = "edr-${var.environment}-hub-public-a"
  }
}

resource "aws_subnet" "hub_public_b" {
  provider                = aws.hub
  vpc_id                  = aws_vpc.hub.id
  cidr_block              = "10.0.2.0/24"
  availability_zone       = "${var.aws_region}b"
  map_public_ip_on_launch = true

  tags = {
    Name = "edr-${var.environment}-hub-public-b"
  }
}

resource "aws_route_table" "hub_public" {
  provider = aws.hub
  vpc_id   = aws_vpc.hub.id

  route {
    cidr_block = "0.0.0.0/0"
    gateway_id = aws_internet_gateway.hub.id
  }

  tags = {
    Name = "edr-${var.environment}-hub-public-rt"
  }
}

resource "aws_route_table_association" "hub_a" {
  provider       = aws.hub
  subnet_id      = aws_subnet.hub_public_a.id
  route_table_id = aws_route_table.hub_public.id
}

resource "aws_route_table_association" "hub_b" {
  provider       = aws.hub
  subnet_id      = aws_subnet.hub_public_b.id
  route_table_id = aws_route_table.hub_public.id
}

# 2. Security Group for Hub Core Services (Gateway, Eureka, SSH)
resource "aws_security_group" "hub_core_sg" {
  provider    = aws.hub
  name        = "edr-${var.environment}-hub-core-sg"
  description = "Allow HTTP/HTTPS, API Gateway, Eureka and Spoke traffic"
  vpc_id      = aws_vpc.hub.id

  ingress {
    description = "API Gateway"
    from_port   = 9000
    to_port     = 9000
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  ingress {
    description = "Eureka Discovery Server"
    from_port   = 8761
    to_port     = 8761
    protocol    = "tcp"
    cidr_blocks = [var.hub_vpc_cidr, var.spoke1_vpc_cidr]
  }

  ingress {
    description = "SSH Bastion Access"
    from_port   = 22
    to_port     = 22
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = {
    Name = "edr-${var.environment}-hub-core-sg"
  }
}

# 3. ECR Repositories for Sprint 1 Docker Images
locals {
  ecr_services = [
    "edr-discovery-server",
    "edr-api-gateway",
    "edr-auth-user-service",
    "edr-report-command-service"
  ]
}

resource "aws_ecr_repository" "services" {
  provider             = aws.hub
  for_each             = toset(local.ecr_services)
  name                 = "${var.environment}/${each.key}"
  image_tag_mutability = "MUTABLE"
  force_delete         = true

  image_scanning_configuration {
    scan_on_push = true
  }

  tags = {
    Name        = "${var.environment}-${each.key}"
    Environment = var.environment
  }
}