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

  ingress {
    description = "HTTP from Cloudflare and public clients"
    from_port   = 80
    to_port     = 80
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  ingress {
    description = "HTTPS from Cloudflare"
    from_port   = 443
    to_port     = 443
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  ingress {
    description = "Grafana LGTM from Hub network"
    from_port   = 3001
    to_port     = 3001
    protocol    = "tcp"
    cidr_blocks = [var.hub_vpc_cidr]
  }

  ingress {
    description = "OTLP telemetry from Spoke 1"
    from_port   = 4317
    to_port     = 4318
    protocol    = "tcp"
    cidr_blocks = [var.spoke1_vpc_cidr]
  }

  ingress {
    description = "Kafka from Spoke 1"
    from_port   = 9092
    to_port     = 9092
    protocol    = "tcp"
    cidr_blocks = [var.spoke1_vpc_cidr]
  }

  ingress {
    description = "Spring Cloud Config Server from Spoke 1"
    from_port   = 8888
    to_port     = 8888
    protocol    = "tcp"
    cidr_blocks = [var.spoke1_vpc_cidr]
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

resource "aws_security_group" "hub_admin_sg" {
  provider    = aws.hub
  name        = "edr-${var.environment}-hub-admin-sg"
  description = "Hub administrative host access and private database connectivity"
  vpc_id      = aws_vpc.hub.id

  ingress {
    description = "Administrative SSH from Hub VPC"
    from_port   = 22
    to_port     = 22
    protocol    = "tcp"
    cidr_blocks = [var.hub_vpc_cidr]
  }

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = {
    Name = "edr-${var.environment}-hub-admin-sg"
  }
}

# 3. ECR Repositories for Sprint 1 Docker Images
locals {
  ecr_services = [
    "edr-discovery-server",
    "edr-api-gateway",
    "edr-auth-user-service",
    "edr-report-command-service",
    "edr-config-server"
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

# 4. Ubuntu 22.04 AMI Lookup for Hub Node
data "aws_ami" "ubuntu_hub" {
  provider    = aws.hub
  most_recent = true
  owners      = ["099720109477"] # Canonical

  filter {
    name   = "name"
    values = ["ubuntu/images/hvm-ssd/ubuntu-jammy-22.04-amd64-server-*"]
  }
}

# 5. Hub Edge Node (API Gateway, Eureka Discovery & Reverse Proxy)
resource "aws_instance" "hub_gateway_node" {
  provider                    = aws.hub
  ami                         = data.aws_ami.ubuntu_hub.id
  instance_type               = "t3.small"
  subnet_id                   = aws_subnet.hub_public_a.id
  vpc_security_group_ids      = [aws_security_group.hub_core_sg.id, aws_security_group.hub_admin_sg.id]
  key_name                    = var.hub_key_name
  associate_public_ip_address = true

  user_data = <<-EOF
              #!/bin/bash
              apt-get update -y
              apt-get install -y docker.io docker-compose-v2 awscli
              systemctl enable docker
              systemctl start docker
              usermod -aG docker ubuntu
              EOF

  tags = {
    Name        = "edr-${var.environment}-hub-gateway-node"
    Environment = var.environment
  }
}

# 6. Static Elastic IP for Cloudflare DNS A-Record
resource "aws_eip" "hub_static_ip" {
  provider = aws.hub
  domain   = "vpc"

  tags = {
    Name        = "edr-${var.environment}-hub-static-eip"
    Environment = var.environment
  }
}

resource "aws_eip_association" "hub_eip_assoc" {
  provider      = aws.hub
  instance_id   = aws_instance.hub_gateway_node.id
  allocation_id = aws_eip.hub_static_ip.id
}

# 7. Allow Spoke 1 Account to pull Docker images from Hub ECR repositories
resource "aws_ecr_repository_policy" "allow_spoke1_pull" {
  provider   = aws.hub
  for_each   = aws_ecr_repository.services
  repository = each.value.name

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Sid    = "AllowSpoke1Pull"
        Effect = "Allow"
        Principal = {
          AWS = "arn:aws:iam::${data.aws_caller_identity.spoke1.account_id}:root"
        }
        Action = [
          "ecr:GetDownloadUrlForLayer",
          "ecr:BatchGetImage",
          "ecr:BatchCheckLayerAvailability"
        ]
      }
    ]
  })
}