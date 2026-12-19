# Raccord avec la chaîne de livraison : deploiement/pipeline/azure.mjs lit TELESOIN_AKS_GROUPE et TELESOIN_AKS_NOM.
# « terraform output -json » se convertit en ces variables par variablesDeLaGrappe() du même module.

output "TELESOIN_AKS_GROUPE" {
  description = "Groupe de ressources de la grappe (variable TELESOIN_AKS_GROUPE de la chaîne)."
  value       = azurerm_kubernetes_cluster.principal.resource_group_name
}

output "TELESOIN_AKS_NOM" {
  description = "Nom de la grappe AKS (variable TELESOIN_AKS_NOM de la chaîne)."
  value       = azurerm_kubernetes_cluster.principal.name
}

# Valeurs du chart qui dépendent de l'abonnement : de quoi écrire le fichier hors dépôt TELESOIN_VALEURS_ABONNEMENT.
# Rien de secret : des noms, des identifiants d'identités et des plages d'adresses.
output "valeurs_helm_abonnement" {
  description = "Valeurs Helm propres à l'abonnement (secrets.keyVault, identites, base, entree.reseau, media)."
  value = {
    images = { registre = azurerm_container_registry.principal.login_server }
    secrets = {
      keyVault = { nom = azurerm_key_vault.principal.name, locataire = var.locataire_id }
    }
    identites = {
      api       = { clientId = azurerm_user_assigned_identity.charge["api"].client_id }
      migration = { clientId = azurerm_user_assigned_identity.charge["migration"].client_id }
      services  = { clientId = azurerm_user_assigned_identity.charge["services"].client_id }
    }
    base = {
      hote   = azurerm_postgresql_flexible_server.principal.fqdn
      reseau = [{ ipBlock = { cidr = azurerm_subnet.postgres.address_prefixes[0] } }]
    }
    entree = {
      reseau = [{ ipBlock = { cidr = azurerm_subnet.passerelle.address_prefixes[0] } }]
    }
    media = {
      ipPublique = azurerm_public_ip.media.ip_address
      servicePublic = {
        annotations = {
          "service.beta.kubernetes.io/azure-pip-name"                     = azurerm_public_ip.media.name
          "service.beta.kubernetes.io/azure-load-balancer-resource-group" = azurerm_resource_group.principal.name
        }
      }
    }
    api = {
      configuration = {
        TELESOIN_COFFRE_DE_CLES        = azurerm_key_vault.principal.vault_uri
        TELESOIN_ENTREPOT_DE_DOCUMENTS = azurerm_storage_account.compte["documents"].primary_blob_endpoint
        TELESOIN_ANCRAGE_ADRESSE       = azurerm_storage_account.compte["documents"].primary_blob_endpoint
      }
    }
  }
}

output "aks_emetteur_oidc" {
  description = "Émetteur OIDC de la grappe, sujet des identités fédérées."
  value       = azurerm_kubernetes_cluster.principal.oidc_issuer_url
}

output "postgres_releve" {
  description = "Réplique de relève en Canada Est, promue lors d'une relève régionale (G-13 § 2)."
  value       = one(azurerm_postgresql_flexible_server.releve[*].fqdn)
}
