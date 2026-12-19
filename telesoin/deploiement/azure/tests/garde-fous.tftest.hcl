# Garde-fous de résidence et de sécurité (US-656, ADR-0277), éprouvés SANS abonnement : fournisseur simulé, plan seul.
mock_provider "azurerm" {
  override_during = plan
  mock_data "azurerm_subscription" {
    defaults = {
      id = "/subscriptions/00000000-0000-0000-0000-000000000000"
    }
  }
  mock_resource "azurerm_resource_group" {
    defaults = {
      id = "/subscriptions/00000000-0000-0000-0000-000000000000/resourceGroups/rg"
    }
  }
  mock_resource "azurerm_virtual_network" {
    defaults = {
      id = "/subscriptions/00000000-0000-0000-0000-000000000000/resourceGroups/rg/providers/Microsoft.Network/virtualNetworks/vnet"
    }
  }
  mock_resource "azurerm_subnet" {
    defaults = {
      id = "/subscriptions/00000000-0000-0000-0000-000000000000/resourceGroups/rg/providers/Microsoft.Network/virtualNetworks/vnet/subnets/snet"
    }
  }
  mock_resource "azurerm_private_dns_zone" {
    defaults = {
      id = "/subscriptions/00000000-0000-0000-0000-000000000000/resourceGroups/rg/providers/Microsoft.Network/privateDnsZones/zone"
    }
  }
  mock_resource "azurerm_public_ip" {
    defaults = {
      id = "/subscriptions/00000000-0000-0000-0000-000000000000/resourceGroups/rg/providers/Microsoft.Network/publicIPAddresses/pip"
    }
  }
  mock_resource "azurerm_key_vault" {
    defaults = {
      id = "/subscriptions/00000000-0000-0000-0000-000000000000/resourceGroups/rg/providers/Microsoft.KeyVault/vaults/kv"
    }
  }
  mock_resource "azurerm_user_assigned_identity" {
    defaults = {
      id = "/subscriptions/00000000-0000-0000-0000-000000000000/resourceGroups/rg/providers/Microsoft.ManagedIdentity/userAssignedIdentities/id"
    }
  }
  mock_resource "azurerm_postgresql_flexible_server" {
    defaults = {
      id = "/subscriptions/00000000-0000-0000-0000-000000000000/resourceGroups/rg/providers/Microsoft.DBforPostgreSQL/flexibleServers/pg"
    }
  }
  mock_resource "azurerm_storage_account" {
    defaults = {
      id = "/subscriptions/00000000-0000-0000-0000-000000000000/resourceGroups/rg/providers/Microsoft.Storage/storageAccounts/st"
    }
  }
  mock_resource "azurerm_storage_container" {
    defaults = {
      id = "/subscriptions/00000000-0000-0000-0000-000000000000/resourceGroups/rg/providers/Microsoft.Storage/storageAccounts/st/blobServices/default/containers/c"
    }
  }
  mock_resource "azurerm_container_registry" {
    defaults = {
      id = "/subscriptions/00000000-0000-0000-0000-000000000000/resourceGroups/rg/providers/Microsoft.ContainerRegistry/registries/acr"
    }
  }
  mock_resource "azurerm_application_gateway" {
    defaults = {
      id = "/subscriptions/00000000-0000-0000-0000-000000000000/resourceGroups/rg/providers/Microsoft.Network/applicationGateways/agw"
    }
  }
  mock_resource "azurerm_web_application_firewall_policy" {
    defaults = {
      id = "/subscriptions/00000000-0000-0000-0000-000000000000/resourceGroups/rg/providers/Microsoft.Network/applicationGatewayWebApplicationFirewallPolicies/waf"
    }
  }
  mock_resource "azurerm_log_analytics_workspace" {
    defaults = {
      id = "/subscriptions/00000000-0000-0000-0000-000000000000/resourceGroups/rg/providers/Microsoft.OperationalInsights/workspaces/log"
    }
  }
  mock_resource "azurerm_monitor_workspace" {
    defaults = {
      id = "/subscriptions/00000000-0000-0000-0000-000000000000/resourceGroups/rg/providers/Microsoft.Monitor/accounts/amw"
    }
  }
  mock_resource "azurerm_dashboard_grafana" {
    defaults = {
      id = "/subscriptions/00000000-0000-0000-0000-000000000000/resourceGroups/rg/providers/Microsoft.Dashboard/grafana/graf"
    }
  }
  mock_resource "azurerm_key_vault_key" {
    defaults = {
      id             = "https://kv.vault.azure.net/keys/cle/0000"
      versionless_id = "https://kv.vault.azure.net/keys/cle"
    }
  }
  mock_resource "azurerm_kubernetes_cluster" {
    defaults = {
      id                          = "/subscriptions/00000000-0000-0000-0000-000000000000/resourceGroups/rg/providers/Microsoft.ContainerService/managedClusters/aks"
      kubelet_identity            = { object_id = "00000000-0000-0000-0000-000000000001", client_id = "00000000-0000-0000-0000-000000000001" }
      identity                    = { type = "SystemAssigned", principal_id = "00000000-0000-0000-0000-000000000002", tenant_id = "00000000-0000-0000-0000-000000000000" }
      ingress_application_gateway = { ingress_application_gateway_identity = [{ object_id = "00000000-0000-0000-0000-000000000003", client_id = "00000000-0000-0000-0000-000000000003", user_assigned_identity_id = "" }] }
    }
  }
  mock_data "azurerm_client_config" {
    defaults = {
      object_id = "00000000-0000-0000-0000-000000000000"
      tenant_id = "00000000-0000-0000-0000-000000000000"
    }
  }
}

# Azure n'admet Bastion que dans un sous-réseau de ce nom : l'identifiant simulé doit le porter.
override_resource {
  target = azurerm_subnet.bastion
  values = {
    id = "/subscriptions/00000000-0000-0000-0000-000000000000/resourceGroups/rg/providers/Microsoft.Network/virtualNetworks/vnet/subnets/AzureBastionSubnet"
  }
}

variables {
  abonnement_id               = "00000000-0000-0000-0000-000000000000"
  locataire_id                = "00000000-0000-0000-0000-000000000000"
  groupe_administrateurs_aks  = "00000000-0000-0000-0000-000000000000"
  postgres_administrateur_mdp = "validation-seulement"
  palier                      = "production"
  plage_reseau                = "10.40.0.0/16"
  plage_reseau_releve         = "10.140.0.0/20"
  version_kubernetes          = "1.31"
  noeuds_application          = { taille = "Standard_D8s_v5", minimum = 3, maximum = 12 }
  postgres                    = { sku = "GP_Standard_D4ds_v5", stockage_mo = 262144, retention_jours = 35, replique_de_releve = true }
  retention_immuable_jours    = 2555
}

run "production" {
  command = plan
  # L'attribution AcrPull lit l'identité kubelet, que seul Azure calcule : elle reste hors du plan simulé.
  plan_options {
    target = [
      azurerm_subscription_policy_assignment.emplacements_autorises,
      azurerm_subscription_policy_assignment.emplacements_autorises_des_groupes,
      azurerm_kubernetes_cluster_node_pool.application,
      azurerm_postgresql_flexible_server.releve,
      azurerm_storage_container_immutability_policy.worm,
      azurerm_federated_identity_credential.charge,
      azurerm_monitor_diagnostic_setting.diagnostic,
      azurerm_security_center_subscription_pricing.defender,
      azurerm_bastion_host.administration,
      azurerm_private_endpoint.grafana,
    ]
  }

  assert {
    condition     = jsondecode(azurerm_subscription_policy_assignment.emplacements_autorises.parameters).listOfAllowedLocations.value == ["canadacentral", "canadaeast"]
    error_message = "La stratégie « emplacements autorisés » doit se limiter à Canada Central et Canada Est."
  }
  assert {
    condition     = azurerm_subscription_policy_assignment.emplacements_autorises.enforce
    error_message = "La stratégie doit être appliquée en refus."
  }
  assert {
    condition     = azurerm_kubernetes_cluster.principal.private_cluster_enabled && azurerm_kubernetes_cluster.principal.local_account_disabled
    error_message = "Grappe privée, comptes locaux désactivés."
  }
  assert {
    condition     = toset(azurerm_kubernetes_cluster.principal.default_node_pool[0].zones) == toset(["1", "2", "3"]) && toset(azurerm_kubernetes_cluster_node_pool.application.zones) == toset(["1", "2", "3"])
    error_message = "Nœuds sur les trois zones."
  }
  assert {
    condition     = azurerm_key_vault.principal.sku_name == "premium" && azurerm_key_vault.principal.purge_protection_enabled
    error_message = "Key Vault Premium, purge protégée."
  }
  assert {
    condition     = azurerm_postgresql_flexible_server.principal.high_availability[0].mode == "ZoneRedundant" && azurerm_postgresql_flexible_server.principal.geo_redundant_backup_enabled
    error_message = "Base redondante entre zones, sauvegardes géoredondantes."
  }
  assert {
    condition     = azurerm_postgresql_flexible_server.releve[0].location == "canadaeast"
    error_message = "Réplique de relève en Canada Est."
  }
  assert {
    condition     = alltrue([for c in azurerm_storage_account.compte : c.account_replication_type == "GZRS" && !c.public_network_access_enabled])
    error_message = "Stockage géoredondant et privé."
  }
  assert {
    condition     = alltrue([for p in azurerm_storage_container_immutability_policy.worm : p.locked])
    error_message = "Copies immuables verrouillées en production."
  }
  assert {
    condition     = azurerm_application_gateway.entree.sku[0].tier == "WAF_v2"
    error_message = "Application Gateway avec WAF."
  }
}

run "region_hors_canada_refusee" {
  command = plan
  variables {
    region = "eastus"
  }
  expect_failures = [var.region]
}

run "releve_hors_canada_refusee" {
  command = plan
  variables {
    region_releve = "westeurope"
  }
  expect_failures = [var.region_releve]
}

run "palier_inconnu_refuse" {
  command = plan
  variables {
    palier = "bac-a-sable"
  }
  expect_failures = [var.palier]
}
