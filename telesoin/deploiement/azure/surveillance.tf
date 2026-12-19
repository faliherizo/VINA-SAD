# Supervision et posture de sécurité (P-04 § 2) : Log Analytics (journaux de la plateforme, Canada Central), espace
# Azure Monitor pour les métriques Prometheus de la grappe, Managed Grafana privé; Defender for Cloud dans
# politique.tf. Aucun journal ne contient de donnée de santé : la base ne journalise aucune requête (donnees.tf).

resource "azurerm_log_analytics_workspace" "principal" {
  name                       = "log-${local.nom}"
  location                   = azurerm_resource_group.principal.location
  resource_group_name        = azurerm_resource_group.principal.name
  sku                        = "PerGB2018"
  retention_in_days          = var.retention_journaux_jours
  internet_ingestion_enabled = true
  internet_query_enabled     = false
  tags                       = local.etiquettes
}

resource "azurerm_monitor_workspace" "principal" {
  name                          = "amw-${local.nom}"
  location                      = azurerm_resource_group.principal.location
  resource_group_name           = azurerm_resource_group.principal.name
  public_network_access_enabled = false
  tags                          = local.etiquettes
}

resource "azurerm_dashboard_grafana" "principal" {
  name                              = "graf-${local.palier_court}-telesoin"
  location                          = azurerm_resource_group.principal.location
  resource_group_name               = azurerm_resource_group.principal.name
  grafana_major_version             = "11"
  sku                               = "Standard"
  zone_redundancy_enabled           = true
  public_network_access_enabled     = false
  api_key_enabled                   = false
  deterministic_outbound_ip_enabled = false
  tags                              = local.etiquettes

  identity {
    type = "SystemAssigned"
  }

  azure_monitor_workspace_integrations {
    resource_id = azurerm_monitor_workspace.principal.id
  }
}

resource "azurerm_private_endpoint" "grafana" {
  name                = "pe-${azurerm_dashboard_grafana.principal.name}"
  location            = azurerm_resource_group.principal.location
  resource_group_name = azurerm_resource_group.principal.name
  subnet_id           = azurerm_subnet.points_prives.id
  tags                = local.etiquettes

  private_service_connection {
    name                           = "grafana"
    private_connection_resource_id = azurerm_dashboard_grafana.principal.id
    subresource_names              = ["grafana"]
    is_manual_connection           = false
  }

  private_dns_zone_group {
    name                 = "grafana"
    private_dns_zone_ids = [azurerm_private_dns_zone.zone["grafana"].id]
  }
}

resource "azurerm_role_assignment" "grafana_lecture" {
  scope                = azurerm_monitor_workspace.principal.id
  role_definition_name = "Monitoring Data Reader"
  principal_id         = azurerm_dashboard_grafana.principal.identity[0].principal_id
}

# Journaux de diagnostic de chaque service géré vers Log Analytics : accès au coffre, refus du WAF, connexions à la base.
locals {
  diagnostics = {
    coffre     = azurerm_key_vault.principal.id
    coffre-rel = azurerm_key_vault.releve.id
    postgres   = azurerm_postgresql_flexible_server.principal.id
    passerelle = azurerm_application_gateway.entree.id
    grappe     = azurerm_kubernetes_cluster.principal.id
    registre   = azurerm_container_registry.principal.id
  }
}

resource "azurerm_monitor_diagnostic_setting" "diagnostic" {
  for_each                       = local.diagnostics
  name                           = "vers-log-analytics"
  target_resource_id             = each.value
  log_analytics_workspace_id     = azurerm_log_analytics_workspace.principal.id
  log_analytics_destination_type = "Dedicated"

  enabled_log {
    category_group = "allLogs"
  }

  enabled_metric {
    category = "AllMetrics"
  }
}

# Journal d'activité de l'abonnement (qui a créé, modifié ou supprimé quoi), conservé avec les autres.
resource "azurerm_monitor_diagnostic_setting" "abonnement" {
  name                       = "journal-d-activite"
  target_resource_id         = data.azurerm_subscription.courant.id
  log_analytics_workspace_id = azurerm_log_analytics_workspace.principal.id

  dynamic "enabled_log" {
    for_each = ["Administrative", "Security", "Policy", "Alert"]
    content {
      category = enabled_log.value
    }
  }
}
