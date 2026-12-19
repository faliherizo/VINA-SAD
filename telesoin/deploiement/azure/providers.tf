# Un abonnement Azure par palier (P-04 § 1, G-03 § 1) : l'identifiant vient de la variable, jamais du dépôt
# (TF_VAR_abonnement_id dans l'environnement de l'exécutant).
provider "azurerm" {
  subscription_id = var.abonnement_id
  tenant_id       = var.locataire_id

  # Comptes de stockage sans clé partagée : Terraform y accède par Entra ID, comme l'API.
  storage_use_azuread = true

  features {
    key_vault {
      # La purge est protégée : une destruction de l'état ne doit jamais effacer une clé d'établissement.
      purge_soft_delete_on_destroy    = false
      recover_soft_deleted_key_vaults = true
    }
    resource_group {
      prevent_deletion_if_contains_resources = true
    }
  }
}
