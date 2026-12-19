# Palier production (P-04 § 1) : abonnement propre. Identifiants hors dépôt :
#   TF_VAR_abonnement_id, TF_VAR_locataire_id, TF_VAR_groupe_administrateurs_aks, TF_VAR_postgres_administrateur_mdp
palier              = "production"
plage_reseau        = "10.40.0.0/16"
plage_reseau_releve = "10.140.0.0/20"
version_kubernetes  = "1.31"

noeuds_application = {
  taille  = "Standard_D8s_v5"
  minimum = 3
  maximum = 12
}

postgres = {
  sku                = "GP_Standard_D4ds_v5"
  stockage_mo        = 262144
  retention_jours    = 35
  replique_de_releve = true
}

# Provisoire : la rétention des copies immuables est fixée avec l'organisme selon son calendrier (G-13 § 3).
retention_immuable_jours = 2555
retention_journaux_jours = 730
