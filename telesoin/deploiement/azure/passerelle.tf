# Entrée publique (P-04 § 2, G-11 § 3) : Application Gateway v2 avec WAF, redondante entre les trois zones, politique
# TLS personnalisée (1.2 au moins, suites ECDHE + AES-GCM seulement). L'entrée est régionale : aucun point de présence
# mondial ne termine le chiffrement.
#
# Les écouteurs, dorsales et règles sont ceux du contrôleur AGIC, traduits de l'Ingress du chart : la configuration
# ci-dessous n'est qu'un amorçage, et Terraform ignore ensuite ce qu'AGIC y écrit. Le certificat public (E-13) est
# importé du Key Vault par l'annotation appgw-ssl-certificate du chart (entree.certificatAppGw).

resource "azurerm_web_application_firewall_policy" "entree" {
  name                = "waf-${local.nom}"
  resource_group_name = azurerm_resource_group.principal.name
  location            = azurerm_resource_group.principal.location
  tags                = local.etiquettes

  policy_settings {
    enabled                     = true
    mode                        = "Prevention"
    request_body_check          = true
    file_upload_limit_in_mb     = 30
    max_request_body_size_in_kb = 2000
  }

  managed_rules {
    managed_rule_set {
      type    = "Microsoft_DefaultRuleSet"
      version = "2.1"
    }
    managed_rule_set {
      type    = "Microsoft_BotManagerRuleSet"
      version = "1.1"
    }
  }
}

resource "azurerm_public_ip" "entree" {
  name                = "pip-${local.nom}-entree"
  location            = azurerm_resource_group.principal.location
  resource_group_name = azurerm_resource_group.principal.name
  allocation_method   = "Static"
  sku                 = "Standard"
  zones               = local.zones
  tags                = local.etiquettes
}

locals {
  amorce = "amorce"
}

resource "azurerm_application_gateway" "entree" {
  name                              = "agw-${local.nom}"
  resource_group_name               = azurerm_resource_group.principal.name
  location                          = azurerm_resource_group.principal.location
  zones                             = local.zones
  firewall_policy_id                = azurerm_web_application_firewall_policy.entree.id
  force_firewall_policy_association = true
  http2_enabled                     = true
  tags                              = local.etiquettes

  sku {
    name = "WAF_v2"
    tier = "WAF_v2"
  }

  autoscale_configuration {
    min_capacity = local.est_production ? 3 : 1
    max_capacity = 10
  }

  identity {
    type         = "UserAssigned"
    identity_ids = [azurerm_user_assigned_identity.passerelle.id]
  }

  ssl_policy {
    policy_type          = "CustomV2"
    min_protocol_version = "TLSv1_2"
    cipher_suites = [
      "TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256",
      "TLS_ECDHE_ECDSA_WITH_AES_256_GCM_SHA384",
      "TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256",
      "TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384",
    ]
  }

  gateway_ip_configuration {
    name      = "passerelle"
    subnet_id = azurerm_subnet.passerelle.id
  }

  frontend_ip_configuration {
    name                 = "publique"
    public_ip_address_id = azurerm_public_ip.entree.id
  }

  frontend_port {
    name = "http"
    port = 80
  }

  backend_address_pool {
    name = local.amorce
  }

  backend_http_settings {
    name                  = local.amorce
    cookie_based_affinity = "Disabled"
    port                  = 443
    protocol              = "Https"
    request_timeout       = 60
  }

  http_listener {
    name                           = local.amorce
    frontend_ip_configuration_name = "publique"
    frontend_port_name             = "http"
    protocol                       = "Http"
  }

  request_routing_rule {
    name                       = local.amorce
    rule_type                  = "Basic"
    priority                   = 20000
    http_listener_name         = local.amorce
    backend_address_pool_name  = local.amorce
    backend_http_settings_name = local.amorce
  }

  lifecycle {
    ignore_changes = [
      backend_address_pool, backend_http_settings, http_listener, request_routing_rule, frontend_port, probe,
      redirect_configuration, ssl_certificate, trusted_root_certificate, url_path_map, rewrite_rule_set, tags,
    ]
  }

  depends_on = [azurerm_role_assignment.coffre]
}
