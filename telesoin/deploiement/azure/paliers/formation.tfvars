# Palier formation (Devis 13.14 : environnement distinct, données fictives; chart : values-demonstration.yaml).
palier              = "formation"
plage_reseau        = "10.42.0.0/16"
plage_reseau_releve = "10.142.0.0/20"
version_kubernetes  = "1.31"

noeuds_application = {
  taille  = "Standard_D4s_v5"
  minimum = 3
  maximum = 6
}

postgres = {
  sku                = "GP_Standard_D2ds_v5"
  stockage_mo        = 65536
  retention_jours    = 7
  replique_de_releve = false
}

retention_immuable_jours = 30
retention_journaux_jours = 90
