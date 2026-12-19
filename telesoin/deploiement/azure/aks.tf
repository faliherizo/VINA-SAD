# Azure Kubernetes Service (P-04 § 2, G-03 § 2, docs/deploiement/04-azure-aks.md § 2) : grappe PRIVÉE (serveur d'API
# sans adresse publique, joint par Bastion ou par l'agent de la chaîne dans le réseau), comptes locaux désactivés,
# authentification Entra ID seulement avec RBAC Azure; nœuds répartis sur les trois zones de Canada Central.
# Azure CNI propulsé par Cilium : sans moteur de politiques, les NetworkPolicy du chart seraient inopérantes.
resource "azurerm_kubernetes_cluster" "principal" {
  name                              = "aks-${local.nom}"
  location                          = azurerm_resource_group.principal.location
  resource_group_name               = azurerm_resource_group.principal.name
  node_resource_group               = "rg-${local.nom}-noeuds"
  dns_prefix_private_cluster        = local.nom
  private_cluster_enabled           = true
  private_dns_zone_id               = "System"
  kubernetes_version                = var.version_kubernetes
  automatic_upgrade_channel         = "patch"
  node_os_upgrade_channel           = "NodeImage"
  sku_tier                          = local.est_production ? "Standard" : "Free"
  local_account_disabled            = true
  role_based_access_control_enabled = true
  oidc_issuer_enabled               = true
  workload_identity_enabled         = true
  azure_policy_enabled              = true
  image_cleaner_enabled             = true
  image_cleaner_interval_hours      = 48
  tags                              = local.etiquettes

  azure_active_directory_role_based_access_control {
    tenant_id              = var.locataire_id
    azure_rbac_enabled     = true
    admin_group_object_ids = [var.groupe_administrateurs_aks]
  }

  default_node_pool {
    name                         = "systeme"
    vm_size                      = "Standard_D4s_v5"
    zones                        = local.zones
    auto_scaling_enabled         = true
    min_count                    = 3
    max_count                    = 6
    vnet_subnet_id               = azurerm_subnet.aks.id
    only_critical_addons_enabled = true
    os_sku                       = "AzureLinux"
    host_encryption_enabled      = true
    temporary_name_for_rotation  = "systemetmp"

    upgrade_settings {
      max_surge = "33%"
    }
  }

  identity {
    type = "SystemAssigned"
  }

  network_profile {
    network_plugin      = "azure"
    network_plugin_mode = "overlay"
    network_data_plane  = "cilium"
    network_policy      = "cilium"
    load_balancer_sku   = "standard"
    outbound_type       = "loadBalancer"
    pod_cidr            = "192.168.0.0/16"
    service_cidr        = "172.20.0.0/16"
    dns_service_ip      = "172.20.0.10"
  }

  # Pilote Secrets Store CSI et fournisseur Azure, avec rotation (secrets.fournisseur = keyvault du chart).
  key_vault_secrets_provider {
    secret_rotation_enabled  = true
    secret_rotation_interval = "2m"
  }

  # Contrôleur AGIC relié à l'Application Gateway : l'Ingress du chart y est traduit (entree.classe).
  ingress_application_gateway {
    gateway_id = azurerm_application_gateway.entree.id
  }

  oms_agent {
    log_analytics_workspace_id      = azurerm_log_analytics_workspace.principal.id
    msi_auth_for_monitoring_enabled = true
  }

  microsoft_defender {
    log_analytics_workspace_id = azurerm_log_analytics_workspace.principal.id
  }

  monitor_metrics {}

  maintenance_window_auto_upgrade {
    frequency   = "Weekly"
    interval    = 1
    duration    = 4
    day_of_week = "Sunday"
    start_time  = "03:00"
    utc_offset  = "-05:00"
  }

  lifecycle {
    ignore_changes = [default_node_pool[0].node_count, kubernetes_version]
  }
}

resource "azurerm_kubernetes_cluster_node_pool" "application" {
  name                    = "application"
  kubernetes_cluster_id   = azurerm_kubernetes_cluster.principal.id
  vm_size                 = var.noeuds_application.taille
  zones                   = local.zones
  auto_scaling_enabled    = true
  min_count               = var.noeuds_application.minimum
  max_count               = var.noeuds_application.maximum
  vnet_subnet_id          = azurerm_subnet.aks.id
  os_sku                  = "AzureLinux"
  host_encryption_enabled = true
  node_labels             = { charge = "application" }
  tags                    = local.etiquettes

  upgrade_settings {
    max_surge = "33%"
  }

  lifecycle {
    ignore_changes = [node_count]
  }
}

# Le contrôleur AGIC gère les règles de la passerelle et lit le réseau qui l'héberge.
locals {
  identite_agic = azurerm_kubernetes_cluster.principal.ingress_application_gateway[0].ingress_application_gateway_identity[0].object_id
  roles_agic = {
    passerelle = { portee = azurerm_application_gateway.entree.id, role = "Contributor" }
    groupe     = { portee = azurerm_resource_group.principal.id, role = "Reader" }
    reseau     = { portee = azurerm_subnet.passerelle.id, role = "Network Contributor" }
    identite   = { portee = azurerm_user_assigned_identity.passerelle.id, role = "Managed Identity Operator" }
  }
}

resource "azurerm_role_assignment" "agic" {
  for_each             = local.roles_agic
  scope                = each.value.portee
  role_definition_name = each.value.role
  principal_id         = local.identite_agic
}

# Le serveur média réserve son adresse publique dédiée dans le groupe principal (media.servicePublic.annotations).
resource "azurerm_role_assignment" "grappe_reseau" {
  scope                = azurerm_resource_group.principal.id
  role_definition_name = "Network Contributor"
  principal_id         = azurerm_kubernetes_cluster.principal.identity[0].principal_id
}

# Adresse publique dédiée au média (G-03 § 4, ADR-0133 § 4.1), redondante entre zones.
resource "azurerm_public_ip" "media" {
  name                = "pip-${local.nom}-media"
  location            = azurerm_resource_group.principal.location
  resource_group_name = azurerm_resource_group.principal.name
  allocation_method   = "Static"
  sku                 = "Standard"
  zones               = local.zones
  tags                = local.etiquettes
}
