# Résidence au Canada (P-04 § 1, G-03 § 1, G-16 § 1 et § 4) : deux stratégies intégrées d'Azure, appliquées en REFUS à
# l'abonnement entier, et non à un groupe de ressources — une ressource créée à la main, hors de ce code, est refusée
# de même. Les ressources « global » (zones DNS privées, Traffic Manager) n'ont pas de région : la stratégie intégrée
# les admet, et elles ne reçoivent aucune donnée de l'organisme.

# « Allowed locations » et « Allowed locations for resource groups » (définitions intégrées, identifiants stables).
locals {
  strategie_emplacements           = "/providers/Microsoft.Authorization/policyDefinitions/e56962a6-4747-49cd-b67b-bf8b01975c4c"
  strategie_emplacements_de_groupe = "/providers/Microsoft.Authorization/policyDefinitions/e765b5de-1225-4ba3-bd56-1ac6695af988"
}

resource "azurerm_subscription_policy_assignment" "emplacements_autorises" {
  name                 = "telesoin-emplacements-autorises"
  display_name         = "Télésoin — emplacements autorisés : Canada Central et Canada Est"
  description          = "Refuse toute ressource hors de Canada Central et de Canada Est (résidence des données, P-04 § 1)."
  subscription_id      = data.azurerm_subscription.courant.id
  policy_definition_id = local.strategie_emplacements
  enforce              = true

  parameters = jsonencode({
    listOfAllowedLocations = { value = local.regions_autorisees }
  })

  non_compliance_message {
    content = "Résidence des données : seules Canada Central et Canada Est sont admises."
  }
}

resource "azurerm_subscription_policy_assignment" "emplacements_autorises_des_groupes" {
  name                 = "telesoin-emplacements-des-groupes"
  display_name         = "Télésoin — emplacements autorisés des groupes de ressources"
  description          = "Les métadonnées d'un groupe de ressources restent aussi au Canada."
  subscription_id      = data.azurerm_subscription.courant.id
  policy_definition_id = local.strategie_emplacements_de_groupe
  enforce              = true

  parameters = jsonencode({
    listOfAllowedLocations = { value = local.regions_autorisees }
  })

  non_compliance_message {
    content = "Résidence des données : seules Canada Central et Canada Est sont admises."
  }
}

# Microsoft Defender for Cloud (P-04 § 2, G-16 § 2) : plans payants sur chaque type de ressource utilisé.
resource "azurerm_security_center_subscription_pricing" "defender" {
  for_each      = toset(["Containers", "KeyVaults", "StorageAccounts", "OpenSourceRelationalDatabases", "Arm", "CloudPosture", "VirtualMachines"])
  tier          = "Standard"
  resource_type = each.value
}
