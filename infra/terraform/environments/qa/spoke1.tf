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
  cidr_block              = "10.1.1.0/24"
  availability_zone       = "${var.aws_region}a"
  map_public_ip_on_launch = true

  tags = {
    Name = "edr-${var.environment}-spoke1-subnet-a"
  }
}

resource "aws_subnet" "spoke1_b" {
  provider                = aws.spoke1
  vpc_id                  = aws_vpc.spoke1.id
  cidr_block              = "10.1.2.0/24"
  availability_zone       = "${var.aws_region}b"
  map_public_ip_on_launch = true

  tags = {
    Name = "edr-${var.environment}-spoke1-subnet-b"
  }
}

resource "aws_route_table" "spoke1" {
  provider = aws.spoke1
  vpc_id   = aws_vpc.spoke1.id

  tags = {
    Name = "edr-${var.environment}-spoke1-rt"
  }
}

resource "aws_route" "spoke1_internet" {
  provider               = aws.spoke1
  route_table_id         = aws_route_table.spoke1.id
  destination_cidr_block = "0.0.0.0/0"
  gateway_id             = aws_internet_gateway.spoke1.id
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

moved {
  from = aws_vpc_peering_connection_accepter.spoke1_accept
  to   = aws_vpc_peering_connection_accepter.spoke1
}

resource "aws_vpc_peering_connection_accepter" "spoke1" {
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
  depends_on                = [aws_vpc_peering_connection_accepter.spoke1]
}

resource "aws_route" "spoke1_to_hub" {
  provider                  = aws.spoke1
  route_table_id            = aws_route_table.spoke1.id
  destination_cidr_block    = var.hub_vpc_cidr
  vpc_peering_connection_id = aws_vpc_peering_connection.hub_to_spoke1.id
  depends_on                = [aws_vpc_peering_connection_accepter.spoke1]
}

resource "aws_vpc_peering_connection_options" "hub_requester" {
  provider                  = aws.hub
  vpc_peering_connection_id = aws_vpc_peering_connection.hub_to_spoke1.id

  requester {
    allow_remote_vpc_dns_resolution = true
  }

  depends_on = [aws_vpc_peering_connection_accepter.spoke1]
}

resource "aws_vpc_peering_connection_options" "spoke1_accepter" {
  provider                  = aws.spoke1
  vpc_peering_connection_id = aws_vpc_peering_connection.hub_to_spoke1.id

  accepter {
    allow_remote_vpc_dns_resolution = true
  }

  depends_on = [aws_vpc_peering_connection_accepter.spoke1]
}

resource "aws_subnet" "spoke1_private_a" {
  provider                = aws.spoke1
  vpc_id                  = aws_vpc.spoke1.id
  cidr_block              = "10.1.3.0/24"
  availability_zone       = "${var.aws_region}a"
  map_public_ip_on_launch = false

  tags = {
    Name = "edr-${var.environment}-spoke1-private-a"
  }
}

resource "aws_subnet" "spoke1_private_b" {
  provider                = aws.spoke1
  vpc_id                  = aws_vpc.spoke1.id
  cidr_block              = "10.1.4.0/24"
  availability_zone       = "${var.aws_region}b"
  map_public_ip_on_launch = false

  tags = {
    Name = "edr-${var.environment}-spoke1-private-b"
  }
}

resource "aws_route_table" "spoke1_private" {
  provider = aws.spoke1
  vpc_id   = aws_vpc.spoke1.id

  tags = {
    Name = "edr-${var.environment}-spoke1-private-rt"
  }
}

resource "aws_route" "spoke1_private_to_hub" {
  provider                  = aws.spoke1
  route_table_id            = aws_route_table.spoke1_private.id
  destination_cidr_block    = var.hub_vpc_cidr
  vpc_peering_connection_id = aws_vpc_peering_connection.hub_to_spoke1.id
  depends_on                = [aws_vpc_peering_connection_accepter.spoke1]
}

resource "aws_route_table_association" "spoke1_private_a" {
  provider       = aws.spoke1
  subnet_id      = aws_subnet.spoke1_private_a.id
  route_table_id = aws_route_table.spoke1_private.id
}

resource "aws_route_table_association" "spoke1_private_b" {
  provider       = aws.spoke1
  subnet_id      = aws_subnet.spoke1_private_b.id
  route_table_id = aws_route_table.spoke1_private.id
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

  iam_instance_profile {
    name = data.aws_iam_instance_profile.lab_instance_profile.name
  }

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
  max_size            = 2
  vpc_zone_identifier = [aws_subnet.spoke1_a.id, aws_subnet.spoke1_b.id]

  launch_template {
    id      = aws_launch_template.spoke1_worker_lt.id
    version = "$Latest"
  }

  instance_refresh {
    strategy = "Rolling"
    preferences {
      min_healthy_percentage = 50
      skip_matching          = true
    }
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

resource "aws_security_group" "spoke1_alb_sg" {
  provider    = aws.spoke1
  name        = "edr-${var.environment}-spoke1-alb-sg"
  description = "Allow Hub API Gateway traffic to Spoke 1 ALB"
  vpc_id      = aws_vpc.spoke1.id

  ingress {
    description = "HTTP from Hub VPC"
    from_port   = 80
    to_port     = 80
    protocol    = "tcp"
    cidr_blocks = [var.hub_vpc_cidr]
  }

  egress {
    from_port   = 8081
    to_port     = 8083
    protocol    = "tcp"
    cidr_blocks = [var.spoke1_vpc_cidr]
  }

  tags = {
    Name = "edr-${var.environment}-spoke1-alb-sg"
  }
}

resource "aws_lb" "spoke1" {
  provider           = aws.spoke1
  name               = "edr-${var.environment}-spoke1-alb"
  internal           = true
  load_balancer_type = "application"
  security_groups    = [aws_security_group.spoke1_alb_sg.id]
  subnets            = [aws_subnet.spoke1_private_a.id, aws_subnet.spoke1_private_b.id]

  tags = {
    Name        = "edr-${var.environment}-spoke1-alb"
    Environment = var.environment
  }
}

resource "aws_lb_target_group" "auth_user_service" {
  provider    = aws.spoke1
  name        = "edr-${var.environment}-auth"
  port        = 8081
  protocol    = "HTTP"
  target_type = "instance"
  vpc_id      = aws_vpc.spoke1.id

  health_check {
    enabled             = true
    path                = "/actuator/health"
    protocol            = "HTTP"
    matcher             = "200"
    interval            = 30
    timeout             = 5
    healthy_threshold   = 2
    unhealthy_threshold = 3
  }
}

resource "aws_lb_target_group" "report_command_service" {
  provider    = aws.spoke1
  name        = "edr-${var.environment}-reports"
  port        = 8082
  protocol    = "HTTP"
  target_type = "instance"
  vpc_id      = aws_vpc.spoke1.id

  health_check {
    enabled             = true
    path                = "/actuator/health"
    protocol            = "HTTP"
    matcher             = "200"
    interval            = 30
    timeout             = 5
    healthy_threshold   = 2
    unhealthy_threshold = 3
  }
}

resource "aws_lb_target_group" "media_storage_service" {
  provider    = aws.spoke1
  name        = "edr-${var.environment}-media"
  port        = 8083
  protocol    = "HTTP"
  target_type = "instance"
  vpc_id      = aws_vpc.spoke1.id

  health_check {
    enabled             = true
    path                = "/actuator/health"
    protocol            = "HTTP"
    matcher             = "200"
    interval            = 30
    timeout             = 5
    healthy_threshold   = 2
    unhealthy_threshold = 3
  }
}

resource "aws_lb_listener" "spoke1_http" {
  provider          = aws.spoke1
  load_balancer_arn = aws_lb.spoke1.arn
  port              = 80
  protocol          = "HTTP"

  default_action {
    type             = "forward"
    target_group_arn = aws_lb_target_group.report_command_service.arn
  }
}

resource "aws_lb_listener_rule" "auth_user_service" {
  provider     = aws.spoke1
  listener_arn = aws_lb_listener.spoke1_http.arn
  priority     = 10

  action {
    type             = "forward"
    target_group_arn = aws_lb_target_group.auth_user_service.arn
  }

  condition {
    path_pattern {
      values = ["/api/v1/auth", "/api/v1/auth/*", "/api/v1/users", "/api/v1/users/*"]
    }
  }
}

resource "aws_lb_listener_rule" "media_storage_service" {
  provider     = aws.spoke1
  listener_arn = aws_lb_listener.spoke1_http.arn
  priority     = 20

  action {
    type             = "forward"
    target_group_arn = aws_lb_target_group.media_storage_service.arn
  }

  condition {
    path_pattern {
      values = ["/api/v1/media", "/api/v1/media/*"]
    }
  }
}

resource "aws_autoscaling_attachment" "auth_user_service" {
  provider               = aws.spoke1
  autoscaling_group_name = aws_autoscaling_group.spoke1_asg.name
  lb_target_group_arn    = aws_lb_target_group.auth_user_service.arn
}

resource "aws_autoscaling_attachment" "report_command_service" {
  provider               = aws.spoke1
  autoscaling_group_name = aws_autoscaling_group.spoke1_asg.name
  lb_target_group_arn    = aws_lb_target_group.report_command_service.arn
}

resource "aws_autoscaling_attachment" "media_storage_service" {
  provider               = aws.spoke1
  autoscaling_group_name = aws_autoscaling_group.spoke1_asg.name
  lb_target_group_arn    = aws_lb_target_group.media_storage_service.arn
}

resource "aws_security_group" "rds_sg" {
  provider    = aws.spoke1
  name        = "edr-${var.environment}-rds-sg"
  description = "Allow PostgreSQL only from Spoke workloads and Hub administration"
  vpc_id      = aws_vpc.spoke1.id

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = {
    Name = "edr-${var.environment}-rds-sg"
  }
}

resource "aws_security_group_rule" "rds_from_spoke1" {
  provider                 = aws.spoke1
  type                     = "ingress"
  description              = "PostgreSQL from Spoke 1 workloads"
  security_group_id        = aws_security_group.rds_sg.id
  from_port                = 5432
  to_port                  = 5432
  protocol                 = "tcp"
  source_security_group_id = aws_security_group.spoke1_workloads_sg.id
}

resource "aws_security_group_rule" "rds_from_hub_admin" {
  provider                 = aws.spoke1
  type                     = "ingress"
  description              = "PostgreSQL from Hub administration"
  security_group_id        = aws_security_group.rds_sg.id
  from_port                = 5432
  to_port                  = 5432
  protocol                 = "tcp"
  source_security_group_id = aws_security_group.hub_core_sg.id

  depends_on = [aws_vpc_peering_connection_accepter.spoke1]
}

resource "aws_db_subnet_group" "spoke1" {
  provider   = aws.spoke1
  name       = "edr-${var.environment}-spoke1-rds-subnets"
  subnet_ids = [aws_subnet.spoke1_private_a.id, aws_subnet.spoke1_private_b.id]

  tags = {
    Name        = "edr-${var.environment}-spoke1-rds-subnets"
    Environment = var.environment
  }
}

resource "aws_db_instance" "postgres" {
  provider                   = aws.spoke1
  identifier                 = "edr-${var.environment}-spoke1-postgres"
  engine                     = "postgres"
  engine_version             = "16.11"
  instance_class             = var.rds_instance_class
  allocated_storage          = 20
  storage_type               = "gp3"
  storage_encrypted          = true
  username                   = var.rds_master_username
  password                   = var.rds_master_password
  port                       = 5432
  db_subnet_group_name       = aws_db_subnet_group.spoke1.name
  vpc_security_group_ids     = [aws_security_group.rds_sg.id]
  publicly_accessible        = false
  multi_az                   = false
  auto_minor_version_upgrade = true
  backup_retention_period    = 7
  deletion_protection        = false
  skip_final_snapshot        = true

  tags = {
    Name        = "edr-${var.environment}-spoke1-postgres"
    Environment = var.environment
  }
}