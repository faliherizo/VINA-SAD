# Stockage objet (P-04 § 2, G-11 § 2, G-13 § 3) : géoredondant entre zones (GZRS), donc répliqué en Canada Est, région
# appariée de Canada Central. Aucune clé partagée, aucun accès public : identité gérée et point de terminaison privé.
#
#   documents    pièces jointes chiffrées en enveloppe par l'API (ADR-0061); témoins du journal en WORM (ADR-0134)
#   sauvegardes  compte DISTINCT (G-13 § 3) : copie immuable des sauvegardes et des journaux de transactions, que même
#                un administrateur ne peut purger avant l'échéance

locals {
  comptes_de_stockage = {
    documents   = "st${local.nom_compact}doc"
    sauvegardes = "st${local.nom_compact}sav"
  }
  conteneurs = {
    documents              = { compte = "documents", immuable = false }
    temoins-du-journal     = { compte = "documents", immuable = true }
    copies-des-sauvegardes = { compte = "sauvegardes", immuable = true }
  }
}

resource "azurerm_storage_account" "compte" {
  for_each                          = local.comptes_de_stockage
  name                              = each.value
  resource_group_name               = azurerm_resource_group.principal.name
  location                          = azurerm_resource_group.principal.location
  account_kind                      = "StorageV2"
  account_tier                      = "Standard"
  account_replication_type          = "GZRS"
  min_tls_version                   = "TLS1_2"
  https_traffic_only_enabled        = true
  allow_nested_items_to_be_public   = false
  shared_access_key_enabled         = false
  public_network_access_enabled     = false
  infrastructure_encryption_enabled = true
  default_to_oauth_authentication   = true
  tags                              = local.etiquettes

  identity {
    type         = "UserAssigned"
    identity_ids = [azurerm_user_assigned_identity.chiffrement.id]
  }

  customer_managed_key {
    key_vault_key_id          = azurerm_key_vault_key.chiffrement_de_service["principal"].versionless_id
    user_assigned_identity_id = azurerm_user_assigned_identity.chiffrement.id
  }

  blob_properties {
    versioning_enabled = true
    delete_retention_policy {
      days = 30
    }
    container_delete_retention_policy {
      days = 30
    }
  }

  network_rules {
    default_action = "Deny"
    bypass         = ["AzureServices"]
  }

  depends_on = [azurerm_role_assignment.chiffrement_principal]
}

resource "azurerm_private_endpoint" "stockage" {
  for_each            = local.comptes_de_stockage
  name                = "pe-${each.value}-blob"
  location            = azurerm_resource_group.principal.location
  resource_group_name = azurerm_resource_group.principal.name
  subnet_id           = azurerm_subnet.points_prives.id
  tags                = local.etiquettes

  private_service_connection {
    name                           = "blob"
    private_connection_resource_id = azurerm_storage_account.compte[each.key].id
    subresource_names              = ["blob"]
    is_manual_connection           = false
  }

  private_dns_zone_group {
    name                 = "blob"
    private_dns_zone_ids = [azurerm_private_dns_zone.zone["blob"].id]
  }
}

resource "azurerm_storage_container" "conteneur" {
  for_each              = local.conteneurs
  name                  = each.key == "temoins-du-journal" ? "telesoin-temoins-du-journal" : "telesoin-${each.key}"
  storage_account_id    = azurerm_storage_account.compte[each.value.compte].id
  container_access_type = "private"
  depends_on            = [azurerm_private_endpoint.stockage]
}

# WORM (G-11 § 2, G-13 § 3) : verrouillée en production — la rétention ne peut alors qu'être prolongée.
resource "azurerm_storage_container_immutability_policy" "worm" {
  for_each                              = { for nom, c in local.conteneurs : nom => c if c.immuable }
  storage_container_resource_manager_id = azurerm_storage_container.conteneur[each.key].id
  immutability_period_in_days           = var.retention_immuable_jours
  protected_append_writes_all_enabled   = true
  locked                                = local.est_production
}

resource "azurerm_role_assignment" "stockage_api" {
  scope                = azurerm_storage_account.compte["documents"].id
  role_definition_name = "Storage Blob Data Contributor"
  principal_id         = azurerm_user_assigned_identity.charge["api"].principal_id
}
