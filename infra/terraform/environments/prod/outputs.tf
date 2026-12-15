output "hub_vpc_id" {
  value = aws_vpc.hub.id
}

output "spoke1_vpc_id" {
  value = aws_vpc.spoke1.id
}

output "vpc_peering_id" {
  value = aws_vpc_peering_connection.hub_to_spoke1.id
}

output "ecr_repository_urls" {
  value = { for k, v in aws_ecr_repository.services : k => v.repository_url }
}

output "spoke1_ecs_cluster_name" {
  value = aws_ecs_cluster.spoke1.name
}

output "hub_static_public_ip" {
  description = "Static Elastic IP for Cloudflare DNS A-record"
  value       = aws_eip.hub_static_ip.public_ip
}

output "spoke1_asg_name" {
  value = aws_autoscaling_group.spoke1_asg.name
}

output "rds_endpoint" {
  description = "DNS address for the private Spoke 1 PostgreSQL RDS instance"
  value       = aws_db_instance.postgres.address
}

output "alb_dns_name" {
  description = "DNS name for the internal Spoke 1 Application Load Balancer"
  value       = aws_lb.spoke1.dns_name
}