data "aws_caller_identity" "spoke1" {
  provider = aws.spoke1
}

# 1. Spoke 1 VPC
resource "aws_vpc" "spoke1" {
  provider             = aws.spoke1
  cidr_block           = var.spoke1_vpc_cidr
  enable_dns_hostnames = true
  enable_dns_support   = true

  tags = {
    Name        = "edr-${var.environment}-spoke1-vpc"
    Environment = var.environment
  }
}

resource "aws_internet_gateway" "spoke1" {
  provider = aws.spoke1
  vpc_id   = aws_vpc.spoke1.id

  tags = {
    Name = "edr-${var.environment}-spoke1-igw"
  }
}

resource "aws_subnet" "spoke1_a" {
  provider                = aws.spoke1
  vpc_id                  = aws_vpc.spoke1.id
  cidr_block              = "10.3.1.0/24"
  availability_zone       = "${var.aws_region}a"
  map_public_ip_on_launch = true

  tags = {
    Name = "edr-${var.environment}-spoke1-subnet-a"
  }
}

resource "aws_subnet" "spoke1_b" {
  provider                = aws.spoke1
  vpc_id                  = aws_vpc.spoke1.id
  cidr_block              = "10.3.2.0/24"
  availability_zone       = "${var.aws_region}b"
  map_public_ip_on_launch = true

  tags = {
    Name = "edr-${var.environment}-spoke1-subnet-b"
  }
}

resource "aws_route_table" "spoke1" {
  provider = aws.spoke1
  vpc_id   = aws_vpc.spoke1.id

  route {
    cidr_block = "0.0.0.0/0"
    gateway_id = aws_internet_gateway.spoke1.id
  }

  tags = {
    Name = "edr-${var.environment}-spoke1-rt"
  }
}

resource "aws_route_table_association" "spoke1_a" {
  provider       = aws.spoke1
  subnet_id      = aws_subnet.spoke1_a.id
  route_table_id = aws_route_table.spoke1.id
}

resource "aws_route_table_association" "spoke1_b" {
  provider       = aws.spoke1
  subnet_id      = aws_subnet.spoke1_b.id
  route_table_id = aws_route_table.spoke1.id
}

# 2. Cross-Account VPC Peering (Hub <-> Spoke 1)
resource "aws_vpc_peering_connection" "hub_to_spoke1" {
  provider      = aws.hub
  vpc_id        = aws_vpc.hub.id
  peer_vpc_id   = aws_vpc.spoke1.id
  peer_owner_id = data.aws_caller_identity.spoke1.account_id
  peer_region   = var.aws_region
  auto_accept   = false

  tags = {
    Name = "edr-${var.environment}-peering-hub-spoke1"
  }
}

resource "aws_vpc_peering_connection_accepter" "spoke1_accept" {
  provider                  = aws.spoke1
  vpc_peering_connection_id = aws_vpc_peering_connection.hub_to_spoke1.id
  auto_accept               = true

  tags = {
    Name = "edr-${var.environment}-peering-spoke1-accepter"
  }
}

# Routing between Hub and Spoke 1
resource "aws_route" "hub_to_spoke1" {
  provider                  = aws.hub
  route_table_id            = aws_route_table.hub_public.id
  destination_cidr_block    = var.spoke1_vpc_cidr
  vpc_peering_connection_id = aws_vpc_peering_connection.hub_to_spoke1.id
  depends_on                = [aws_vpc_peering_connection_accepter.spoke1_accept]
}

resource "aws_route" "spoke1_to_hub" {
  provider                  = aws.spoke1
  route_table_id            = aws_route_table.spoke1.id
  destination_cidr_block    = var.hub_vpc_cidr
  vpc_peering_connection_id = aws_vpc_peering_connection.hub_to_spoke1.id
  depends_on                = [aws_vpc_peering_connection_accepter.spoke1_accept]
}

# 3. ECS Cluster for Spoke 1 Microservices & n8n
resource "aws_ecs_cluster" "spoke1" {
  provider = aws.spoke1
  name     = "edr-${var.environment}-spoke1-cluster"

  setting {
    name  = "containerInsights"
    value = "disabled" # Disabled to save AWS Academy credits
  }

  tags = {
    Name        = "edr-${var.environment}-spoke1-cluster"
    Environment = var.environment
  }
}

# 4. Security Group for Spoke 1 Workloads (Microservices, Postgres, RabbitMQ, n8n)
resource "aws_security_group" "spoke1_workloads_sg" {
  provider    = aws.spoke1
  name        = "edr-${var.environment}-spoke1-workloads-sg"
  description = "Allow internal traffic from Hub VPC and Spoke 1 VPC"
  vpc_id      = aws_vpc.spoke1.id

  ingress {
    description = "All traffic from Hub VPC (API Gateway & Eureka)"
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = [var.hub_vpc_cidr]
  }

  ingress {
    description = "Internal Spoke 1 traffic"
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = [var.spoke1_vpc_cidr]
  }

  ingress {
    description = "SSH Access"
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
    Name = "edr-${var.environment}-spoke1-workloads-sg"
  }
}

# 5. Ubuntu 22.04 AMI Lookup for Spoke 1 ASG Workers
data "aws_ami" "ubuntu_spoke1" {
  provider    = aws.spoke1
  most_recent = true
  owners      = ["099720109477"]

  filter {
    name   = "name"
    values = ["ubuntu/images/hvm-ssd/ubuntu-jammy-22.04-amd64-server-*"]
  }
}

# 6. Launch Template + Auto Scaling Group (ASG) for Spoke 1 Compute Nodes
resource "aws_launch_template" "spoke1_worker_lt" {
  provider      = aws.spoke1
  name_prefix   = "edr-${var.environment}-spoke1-lt-"
  image_id      = data.aws_ami.ubuntu_spoke1.id
  instance_type = "t3.medium"
  key_name      = var.spoke1_key_name

  vpc_security_group_ids = [aws_security_group.spoke1_workloads_sg.id]

  user_data = base64encode(<<-EOF
              #!/bin/bash
              apt-get update -y
              apt-get install -y docker.io docker-compose-v2 awscli
              systemctl enable docker
              systemctl start docker
              usermod -aG docker ubuntu
              echo "ECS_CLUSTER=${aws_ecs_cluster.spoke1.name}" >> /etc/ecs/ecs.config
              EOF
  )

  tag_specifications {
    resource_type = "instance"
    tags = {
      Name        = "edr-${var.environment}-spoke1-asg-node"
      Environment = var.environment
    }
  }
}

resource "aws_autoscaling_group" "spoke1_asg" {
  provider            = aws.spoke1
  name                = "edr-${var.environment}-spoke1-asg"
  desired_capacity    = 1
  min_size            = 1
  max_size            = 3
  vpc_zone_identifier = [aws_subnet.spoke1_a.id, aws_subnet.spoke1_b.id]

  launch_template {
    id      = aws_launch_template.spoke1_worker_lt.id
    version = "$Latest"
  }

  tag {
    key                 = "Name"
    value               = "edr-${var.environment}-spoke1-asg-node"
    propagate_at_launch = true
  }

  tag {
    key                 = "Environment"
    value               = var.environment
    propagate_at_launch = true
  }
}