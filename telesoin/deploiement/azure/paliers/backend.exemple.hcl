# Copier en <palier>.backend.hcl (non versionné) : un état par palier, dans le compte d'état de son propre abonnement,
# en Canada Central, chiffré, accès par Entra ID seulement.
#   terraform init -backend-config=paliers/<palier>.backend.hcl
resource_group_name  = "<groupe de l'état Terraform>"
storage_account_name = "<compte de stockage de l'état>"
container_name       = "tfstate"
key                  = "telesoin-<palier>.tfstate"
use_azuread_auth     = true
