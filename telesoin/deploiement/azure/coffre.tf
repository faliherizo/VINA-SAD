# Azure Key Vault Premium (P-04 § 2, G-11 § 4) : clés en module matériel, non exportables; suppression réversible et
# purge PROTÉGÉE — une clé d'établissement détruite par erreur rendrait ses documents illisibles. Accès public fermé :
# l'exécutant de Terraform et l'API passent par le point de terminaison privé.

resource "azurerm_key_vault" "principal" {
  name                          = "kv-${local.nom_compact}"
  location                      = azurerm_resource_group.principal.location
  resource_group_name           = azurerm_resource_group.principal.name
  tenant_id                     = var.locataire_id
  sku_name                      = "premium"
  purge_protection_enabled      = true
  soft_delete_retention_days    = 90
  rbac_authorization_enabled    = true
  public_network_access_enabled = false
  tags                          = local.etiquettes

  # « AzureServices » : le chiffrement de service de Flexible Server et du stockage lit la clé sans passer par le réseau.
  network_acls {
    default_action = "Deny"
    bypass         = "AzureServices"
  }
}

# Coffre de la relève : les sauvegardes géoredondantes et la réplique chiffrées par clé gérée exigent une clé de leur
# propre région.
resource "azurerm_key_vault" "releve" {
  name                          = "kv-${local.nom_compact}-rel"
  location                      = azurerm_resource_group.releve.location
  resource_group_name           = azurerm_resource_group.releve.name
  tenant_id                     = var.locataire_id
  sku_name                      = "premium"
  purge_protection_enabled      = true
  soft_delete_retention_days    = 90
  rbac_authorization_enabled    = true
  public_network_access_enabled = false
  tags                          = local.etiquettes

  network_acls {
    default_action = "Deny"
    bypass         = "AzureServices"
  }
}

locals {
  coffres = {
    principal = { coffre = azurerm_key_vault.principal, sous_reseau = azurerm_subnet.points_prives.id, groupe = azurerm_resource_group.principal }
    releve    = { coffre = azurerm_key_vault.releve, sous_reseau = azurerm_subnet.points_prives_releve.id, groupe = azurerm_resource_group.releve }
  }
}

resource "azurerm_private_endpoint" "coffre" {
  for_each            = local.coffres
  name                = "pe-${each.value.coffre.name}"
  location            = each.value.groupe.location
  resource_group_name = each.value.groupe.name
  subnet_id           = each.value.sous_reseau
  tags                = local.etiquettes

  private_service_connection {
    name                           = "coffre"
    private_connection_resource_id = each.value.coffre.id
    subresource_names              = ["vault"]
    is_manual_connection           = false
  }

  private_dns_zone_group {
    name                 = "coffre"
    private_dns_zone_ids = [azurerm_private_dns_zone.zone["coffre"].id]
  }
}

# L'exécutant crée les clés de chiffrement de service; l'administration courante passe par l'élévation juste-à-temps.
resource "azurerm_role_assignment" "executant_cles" {
  for_each             = local.coffres
  scope                = each.value.coffre.id
  role_definition_name = "Key Vault Crypto Officer"
  principal_id         = data.azurerm_client_config.courant.object_id
}

resource "azurerm_key_vault_key" "chiffrement_de_service" {
  for_each     = local.coffres
  name         = "telesoin-chiffrement-de-service"
  key_vault_id = each.value.coffre.id
  key_type     = "RSA-HSM"
  key_size     = 3072
  key_opts     = ["wrapKey", "unwrapKey"]
  tags         = local.etiquettes

  rotation_policy {
    automatic {
      time_before_expiry = "P30D"
    }
    expire_after         = "P2Y"
    notify_before_expiry = "P60D"
  }

  depends_on = [azurerm_role_assignment.executant_cles, azurerm_private_endpoint.coffre]
}

resource "azurerm_role_assignment" "chiffrement_principal" {
  scope                = azurerm_key_vault.principal.id
  role_definition_name = "Key Vault Crypto Service Encryption User"
  principal_id         = azurerm_user_assigned_identity.chiffrement.principal_id
}

resource "azurerm_role_assignment" "chiffrement_releve" {
  scope                = azurerm_key_vault.releve.id
  role_definition_name = "Key Vault Crypto Service Encryption User"
  principal_id         = azurerm_user_assigned_identity.chiffrement_releve.principal_id
}

# Chaque fonction lit ses secrets (le chart en nomme la liste, secrets.objetsKeyVault); l'API seule utilise les clés
# des établissements (ADR-0060), sans pouvoir les exporter ni les supprimer.
locals {
  roles_du_coffre = {
    api-secrets       = { identite = azurerm_user_assigned_identity.charge["api"].principal_id, role = "Key Vault Secrets User" }
    api-cles          = { identite = azurerm_user_assigned_identity.charge["api"].principal_id, role = "Key Vault Crypto User" }
    migration-secrets = { identite = azurerm_user_assigned_identity.charge["migration"].principal_id, role = "Key Vault Secrets User" }
    services-secrets  = { identite = azurerm_user_assigned_identity.charge["services"].principal_id, role = "Key Vault Secrets User" }
    passerelle        = { identite = azurerm_user_assigned_identity.passerelle.principal_id, role = "Key Vault Secrets User" }
  }
}

resource "azurerm_role_assignment" "coffre" {
  for_each             = local.roles_du_coffre
  scope                = azurerm_key_vault.principal.id
  role_definition_name = each.value.role
  principal_id         = each.value.identite
}
