# Azure Database for PostgreSQL – Flexible Server 16 (P-04 § 2, G-13 § 1) : haute disponibilité redondante entre zones
# (réplique synchrone, bascule automatique), sauvegardes géoredondantes vers Canada Est, réplique asynchrone en
# Canada Est pour la relève régionale. Accès privé seulement; chiffrement par clé gérée par VINA (G-11 § 2).
#
# Le mot de passe de l'administrateur (propriétaire du schéma, ADR-0114) n'est pas tiré ici : il serait écrit dans
# l'état. Il est posé au Key Vault par l'exploitation, puis donné à Terraform par TF_VAR_postgres_administrateur_mdp
# le temps de la création.

variable "postgres_administrateur_mdp" {
  description = "Mot de passe initial du propriétaire du schéma (secret du Key Vault telesoin-bd-proprietaire-motdepasse). Hors dépôt."
  type        = string
  sensitive   = true
}

resource "azurerm_postgresql_flexible_server" "principal" {
  name                          = "psql-${local.nom}"
  resource_group_name           = azurerm_resource_group.principal.name
  location                      = azurerm_resource_group.principal.location
  version                       = "16"
  sku_name                      = var.postgres.sku
  storage_mb                    = var.postgres.stockage_mo
  auto_grow_enabled             = true
  administrator_login           = "telesoin"
  administrator_password        = var.postgres_administrateur_mdp
  delegated_subnet_id           = azurerm_subnet.postgres.id
  private_dns_zone_id           = azurerm_private_dns_zone.zone["postgres"].id
  public_network_access_enabled = false
  zone                          = "1"
  backup_retention_days         = var.postgres.retention_jours
  geo_redundant_backup_enabled  = true
  tags                          = local.etiquettes

  high_availability {
    mode                      = "ZoneRedundant"
    standby_availability_zone = "2"
  }

  authentication {
    active_directory_auth_enabled = true
    password_auth_enabled         = true
    tenant_id                     = var.locataire_id
  }

  identity {
    type         = "UserAssigned"
    identity_ids = [azurerm_user_assigned_identity.chiffrement.id]
  }

  customer_managed_key {
    key_vault_key_id                     = azurerm_key_vault_key.chiffrement_de_service["principal"].versionless_id
    primary_user_assigned_identity_id    = azurerm_user_assigned_identity.chiffrement.id
    geo_backup_key_vault_key_id          = azurerm_key_vault_key.chiffrement_de_service["releve"].versionless_id
    geo_backup_user_assigned_identity_id = azurerm_user_assigned_identity.chiffrement_releve.id
  }

  maintenance_window {
    day_of_week  = 0
    start_hour   = 3
    start_minute = 0
  }

  depends_on = [
    azurerm_private_dns_zone_virtual_network_link.lien,
    azurerm_role_assignment.chiffrement_principal,
    azurerm_role_assignment.chiffrement_releve,
  ]

  lifecycle {
    # Après une bascule de haute disponibilité, la zone principale et celle de la veille s'échangent.
    ignore_changes = [zone, high_availability[0].standby_availability_zone, administrator_password]
  }
}

resource "azurerm_postgresql_flexible_server_database" "telesoin" {
  name      = "telesoin"
  server_id = azurerm_postgresql_flexible_server.principal.id
  charset   = "UTF8"
  collation = "en_US.utf8"
}

# Transport (ADR-0116) : TLS 1.2 au moins, toute connexion en clair refusée par la base elle-même. Journalisation des
# connexions sans contenu de requête (log_statement = none : aucune donnée de santé dans les journaux).
locals {
  parametres_postgres = {
    require_secure_transport = "on"
    ssl_min_protocol_version = "TLSv1.2"
    log_connections          = "on"
    log_disconnections       = "on"
    log_statement            = "none"
    "azure.extensions"       = "PGCRYPTO,BTREE_GIST"
  }
}

resource "azurerm_postgresql_flexible_server_configuration" "parametre" {
  for_each  = local.parametres_postgres
  name      = each.key
  server_id = azurerm_postgresql_flexible_server.principal.id
  value     = each.value
}

# Réplique de relève en Canada Est (G-13 § 1) : promue en cas de perte de la région principale. Canada Est n'offre pas
# de zones de disponibilité.
resource "azurerm_postgresql_flexible_server" "releve" {
  count                         = var.postgres.replique_de_releve ? 1 : 0
  name                          = "psql-${local.nom}-releve"
  resource_group_name           = azurerm_resource_group.releve.name
  location                      = azurerm_resource_group.releve.location
  create_mode                   = "Replica"
  source_server_id              = azurerm_postgresql_flexible_server.principal.id
  version                       = "16"
  sku_name                      = var.postgres.sku
  storage_mb                    = var.postgres.stockage_mo
  delegated_subnet_id           = azurerm_subnet.postgres_releve.id
  private_dns_zone_id           = azurerm_private_dns_zone.zone["postgres"].id
  public_network_access_enabled = false
  tags                          = local.etiquettes

  identity {
    type         = "UserAssigned"
    identity_ids = [azurerm_user_assigned_identity.chiffrement_releve.id]
  }

  customer_managed_key {
    key_vault_key_id                  = azurerm_key_vault_key.chiffrement_de_service["releve"].versionless_id
    primary_user_assigned_identity_id = azurerm_user_assigned_identity.chiffrement_releve.id
  }

  depends_on = [azurerm_postgresql_flexible_server_configuration.parametre]

  lifecycle {
    ignore_changes = [zone]
  }
}
