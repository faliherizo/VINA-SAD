# Identités de charge de travail (ADR-0136) : une par fonction, fédérée au compte de service du chart; aucune ne
# porte de secret. La migration seule lit le mot de passe du propriétaire du schéma (ADR-0114).
locals {
  identites_de_charge = {
    api       = [{ espace = var.espace_de_noms, compte = "telesoin-api" }]
    migration = [{ espace = var.espace_de_noms, compte = "telesoin-migration" }]
    services = [
      { espace = var.espace_de_noms, compte = "telesoin-services" },
      # Le géocodeur de la cartographie tourne dans son propre espace de noms (ADR-0277) et lit le certificat interne.
      { espace = var.espace_de_noms_geocodeur, compte = "telesoin-services" },
    ]
  }
  federations = merge([
    for fonction, comptes in local.identites_de_charge : {
      for compte in comptes : "${fonction}-${compte.espace}" => merge(compte, { fonction = fonction })
    }
  ]...)
}

resource "azurerm_user_assigned_identity" "charge" {
  for_each            = local.identites_de_charge
  name                = "id-${local.nom}-${each.key}"
  location            = azurerm_resource_group.principal.location
  resource_group_name = azurerm_resource_group.principal.name
  tags                = local.etiquettes
}

resource "azurerm_federated_identity_credential" "charge" {
  for_each                  = local.federations
  name                      = each.key
  user_assigned_identity_id = azurerm_user_assigned_identity.charge[each.value.fonction].id
  audience                  = ["api://AzureADTokenExchange"]
  issuer                    = azurerm_kubernetes_cluster.principal.oidc_issuer_url
  subject                   = "system:serviceaccount:${each.value.espace}:${each.value.compte}"
}

# Chiffrement de service par clés gérées par VINA (G-11 § 2) : base, réplique, comptes de stockage.
resource "azurerm_user_assigned_identity" "chiffrement" {
  name                = "id-${local.nom}-chiffrement"
  location            = azurerm_resource_group.principal.location
  resource_group_name = azurerm_resource_group.principal.name
  tags                = local.etiquettes
}

resource "azurerm_user_assigned_identity" "chiffrement_releve" {
  name                = "id-${local.nom}-chiffrement-releve"
  location            = azurerm_resource_group.releve.location
  resource_group_name = azurerm_resource_group.releve.name
  tags                = local.etiquettes
}

# L'Application Gateway lit le certificat public au Key Vault (P-04 § 2), sans secret.
resource "azurerm_user_assigned_identity" "passerelle" {
  name                = "id-${local.nom}-passerelle"
  location            = azurerm_resource_group.principal.location
  resource_group_name = azurerm_resource_group.principal.name
  tags                = local.etiquettes
}
