provider "aws" {
  alias   = "hub"
  region  = var.aws_region
  profile = "edr-qa-hub"
}

provider "aws" {
  alias   = "spoke1"
  region  = var.aws_region
  profile = "edr-qa-spoke1"
}