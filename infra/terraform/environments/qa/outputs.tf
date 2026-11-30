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