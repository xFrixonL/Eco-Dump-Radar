provider "aws" {
  alias   = "hub"
  region  = var.aws_region
  profile = "edr-prod-hub"
}

provider "aws" {
  alias   = "spoke1"
  region  = var.aws_region
  profile = "edr-prod-spoke1"
}