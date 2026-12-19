locals {
  # Résidence des données (P-04 § 1, G-16 § 1) : la stratégie « emplacements autorisés » et toute ressource de ce code
  # se limitent à ces deux régions. deploiement/pipeline/politique-azure.test.mjs refuse toute autre région écrite ici.
  regions_autorisees = ["canadacentral", "canadaeast"]

  zones = ["1", "2", "3"]

  # Abréviations des noms sans tiret (coffre, stockage, registre : 24 caractères au plus).
  palier_court = { production = "prd", test = "tst", formation = "frm" }[var.palier]
  nom          = "telesoin-${var.palier}"
  nom_compact  = "telesoin${local.palier_court}"

  est_production = var.palier == "production"

  etiquettes = merge({
    projet    = "telesoin"
    palier    = var.palier
    gere_par  = "terraform"
    residence = "canada"
  }, var.etiquettes)
}

data "azurerm_client_config" "courant" {}

data "azurerm_subscription" "courant" {}
