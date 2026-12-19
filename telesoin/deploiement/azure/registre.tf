# Registre d'images (G-03 § 4, G-13 § 1) : Premium pour le point de terminaison privé et la géoréplication vers la
# relève. Les images sont promues par empreinte (ADR-0162) et tirées par l'identité de la grappe, sans compte admin.
resource "azurerm_container_registry" "principal" {
  name                          = "acr${local.nom_compact}"
  resource_group_name           = azurerm_resource_group.principal.name
  location                      = azurerm_resource_group.principal.location
  sku                           = "Premium"
  admin_enabled                 = false
  public_network_access_enabled = false
  zone_redundancy_enabled       = true
  anonymous_pull_enabled        = false
  network_rule_bypass_option    = "AzureServices"
  tags                          = local.etiquettes

  georeplications {
    location                = var.region_releve
    zone_redundancy_enabled = false
    tags                    = local.etiquettes
  }
}

resource "azurerm_private_endpoint" "registre" {
  name                = "pe-${azurerm_container_registry.principal.name}"
  location            = azurerm_resource_group.principal.location
  resource_group_name = azurerm_resource_group.principal.name
  subnet_id           = azurerm_subnet.points_prives.id
  tags                = local.etiquettes

  private_service_connection {
    name                           = "registre"
    private_connection_resource_id = azurerm_container_registry.principal.id
    subresource_names              = ["registry"]
    is_manual_connection           = false
  }

  private_dns_zone_group {
    name                 = "registre"
    private_dns_zone_ids = [azurerm_private_dns_zone.zone["registre"].id]
  }
}

resource "azurerm_role_assignment" "grappe_tire_les_images" {
  scope                = azurerm_container_registry.principal.id
  role_definition_name = "AcrPull"
  principal_id         = azurerm_kubernetes_cluster.principal.kubelet_identity[0].object_id
}
