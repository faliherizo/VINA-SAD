terraform {
  required_version = ">= 1.7"

  required_providers {
    azurerm = {
      source  = "hashicorp/azurerm"
      version = "~> 4.81"
    }
  }

  # Un état par palier, donc par abonnement : la configuration du compte d'état est fournie à l'initialisation
  # (terraform init -backend-config=paliers/<palier>.backend.hcl, fichier hors dépôt). Aucun nom n'est écrit ici.
  backend "azurerm" {}
}
