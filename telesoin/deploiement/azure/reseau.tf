# Réseau privé (G-03 § 4 et § 5) : base, coffre, stockage et registre ne sont joignables que par points de terminaison
# privés ou sous-réseau délégué; la grappe est privée. Seules entrées publiques : l'Application Gateway (443) et
# l'adresse dédiée du média, posée par le chart sur l'équilibreur de la grappe.

resource "azurerm_resource_group" "principal" {
  name     = "rg-${local.nom}"
  location = var.region
  tags     = local.etiquettes
}

resource "azurerm_resource_group" "releve" {
  name     = "rg-${local.nom}-releve"
  location = var.region_releve
  tags     = local.etiquettes
}

resource "azurerm_virtual_network" "principal" {
  name                = "vnet-${local.nom}"
  location            = azurerm_resource_group.principal.location
  resource_group_name = azurerm_resource_group.principal.name
  address_space       = [var.plage_reseau]
  tags                = local.etiquettes
}

resource "azurerm_subnet" "aks" {
  name                 = "snet-aks"
  resource_group_name  = azurerm_resource_group.principal.name
  virtual_network_name = azurerm_virtual_network.principal.name
  address_prefixes     = [cidrsubnet(var.plage_reseau, 4, 0)]
}

# Sous-réseau dédié de l'Application Gateway : seule origine admise vers l'interface et la signalisation média
# (entree.reseau du chart).
resource "azurerm_subnet" "passerelle" {
  name                 = "snet-passerelle"
  resource_group_name  = azurerm_resource_group.principal.name
  virtual_network_name = azurerm_virtual_network.principal.name
  address_prefixes     = [cidrsubnet(var.plage_reseau, 8, 16)]
}

resource "azurerm_subnet" "points_prives" {
  name                              = "snet-points-prives"
  resource_group_name               = azurerm_resource_group.principal.name
  virtual_network_name              = azurerm_virtual_network.principal.name
  address_prefixes                  = [cidrsubnet(var.plage_reseau, 8, 17)]
  private_endpoint_network_policies = "Enabled"
}

# Sous-réseau délégué à Flexible Server : la base n'a aucune adresse publique (base.reseau du chart).
resource "azurerm_subnet" "postgres" {
  name                 = "snet-postgres"
  resource_group_name  = azurerm_resource_group.principal.name
  virtual_network_name = azurerm_virtual_network.principal.name
  address_prefixes     = [cidrsubnet(var.plage_reseau, 8, 18)]

  delegation {
    name = "flexible-server"
    service_delegation {
      name    = "Microsoft.DBforPostgreSQL/flexibleServers"
      actions = ["Microsoft.Network/virtualNetworks/subnets/join/action"]
    }
  }
}

# Le nom est imposé par Azure.
resource "azurerm_subnet" "bastion" {
  name                 = "AzureBastionSubnet"
  resource_group_name  = azurerm_resource_group.principal.name
  virtual_network_name = azurerm_virtual_network.principal.name
  address_prefixes     = [cidrsubnet(var.plage_reseau, 10, 76)]
}

# Réseau de relève en Canada Est : la réplique de la base en accès privé exige un sous-réseau délégué de sa région.
resource "azurerm_virtual_network" "releve" {
  name                = "vnet-${local.nom}-releve"
  location            = azurerm_resource_group.releve.location
  resource_group_name = azurerm_resource_group.releve.name
  address_space       = [var.plage_reseau_releve]
  tags                = local.etiquettes
}

resource "azurerm_subnet" "postgres_releve" {
  name                 = "snet-postgres"
  resource_group_name  = azurerm_resource_group.releve.name
  virtual_network_name = azurerm_virtual_network.releve.name
  address_prefixes     = [cidrsubnet(var.plage_reseau_releve, 4, 0)]

  delegation {
    name = "flexible-server"
    service_delegation {
      name    = "Microsoft.DBforPostgreSQL/flexibleServers"
      actions = ["Microsoft.Network/virtualNetworks/subnets/join/action"]
    }
  }
}

resource "azurerm_subnet" "points_prives_releve" {
  name                              = "snet-points-prives"
  resource_group_name               = azurerm_resource_group.releve.name
  virtual_network_name              = azurerm_virtual_network.releve.name
  address_prefixes                  = [cidrsubnet(var.plage_reseau_releve, 4, 1)]
  private_endpoint_network_policies = "Enabled"
}

resource "azurerm_virtual_network_peering" "principal_vers_releve" {
  name                      = "vers-releve"
  resource_group_name       = azurerm_resource_group.principal.name
  virtual_network_name      = azurerm_virtual_network.principal.name
  remote_virtual_network_id = azurerm_virtual_network.releve.id
  allow_forwarded_traffic   = false
}

resource "azurerm_virtual_network_peering" "releve_vers_principal" {
  name                      = "vers-principal"
  resource_group_name       = azurerm_resource_group.releve.name
  virtual_network_name      = azurerm_virtual_network.releve.name
  remote_virtual_network_id = azurerm_virtual_network.principal.id
  allow_forwarded_traffic   = false
}

# Zones DNS privées des points de terminaison, reliées aux deux réseaux : la relève résout les mêmes noms.
locals {
  zones_dns_privees = {
    coffre   = "privatelink.vaultcore.azure.net"
    blob     = "privatelink.blob.core.windows.net"
    registre = "privatelink.azurecr.io"
    grafana  = "privatelink.grafana.azure.com"
    postgres = "${local.nom}.private.postgres.database.azure.com"
  }
  reseaux_relies = {
    principal = azurerm_virtual_network.principal.id
    releve    = azurerm_virtual_network.releve.id
  }
  liens_dns = {
    for paire in setproduct(keys(local.zones_dns_privees), keys(local.reseaux_relies)) :
    "${paire[0]}-${paire[1]}" => { zone = paire[0], reseau = paire[1] }
  }
}

resource "azurerm_private_dns_zone" "zone" {
  for_each            = local.zones_dns_privees
  name                = each.value
  resource_group_name = azurerm_resource_group.principal.name
  tags                = local.etiquettes
}

resource "azurerm_private_dns_zone_virtual_network_link" "lien" {
  for_each              = local.liens_dns
  name                  = each.key
  resource_group_name   = azurerm_resource_group.principal.name
  private_dns_zone_name = azurerm_private_dns_zone.zone[each.value.zone].name
  virtual_network_id    = local.reseaux_relies[each.value.reseau]
  registration_enabled  = false
  tags                  = local.etiquettes
}

# Azure Bastion (P-04 § 1) : seul chemin d'administration, sessions journalisées; aucune machine n'a d'adresse publique.
resource "azurerm_public_ip" "bastion" {
  name                = "pip-${local.nom}-bastion"
  location            = azurerm_resource_group.principal.location
  resource_group_name = azurerm_resource_group.principal.name
  allocation_method   = "Static"
  sku                 = "Standard"
  zones               = local.zones
  tags                = local.etiquettes
}

resource "azurerm_bastion_host" "administration" {
  name                = "bas-${local.nom}"
  location            = azurerm_resource_group.principal.location
  resource_group_name = azurerm_resource_group.principal.name
  # Premium : enregistrement des sessions d'administration (G-03 § 4, « sessions enregistrées »).
  sku                       = "Premium"
  tunneling_enabled         = true
  session_recording_enabled = true
  tags                      = local.etiquettes

  ip_configuration {
    name                 = "configuration"
    subnet_id            = azurerm_subnet.bastion.id
    public_ip_address_id = azurerm_public_ip.bastion.id
  }
}
