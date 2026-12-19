# Les valeurs propres à un palier viennent de paliers/<palier>.tfvars (versionné, rien de secret); les identifiants de
# l'abonnement et du locataire, de l'environnement de l'exécutant (TF_VAR_abonnement_id, TF_VAR_locataire_id).

variable "abonnement_id" {
  description = "Identifiant de l'abonnement Azure du palier (un abonnement par palier). Hors dépôt."
  type        = string
  validation {
    condition     = can(regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$", var.abonnement_id))
    error_message = "Identifiant d'abonnement attendu (GUID en minuscules)."
  }
}

variable "locataire_id" {
  description = "Locataire Entra ID de VINA. Hors dépôt."
  type        = string
  validation {
    condition     = can(regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$", var.locataire_id))
    error_message = "Identifiant de locataire attendu (GUID en minuscules)."
  }
}

variable "palier" {
  description = "Palier hébergé par cet abonnement (P-04 § 1 : production, test et formation dans des abonnements distincts)."
  type        = string
  validation {
    condition     = contains(["production", "test", "formation"], var.palier)
    error_message = "Palier inconnu : production, test ou formation."
  }
}

variable "region" {
  description = "Région principale : Canada Central (Toronto), seule région canadienne à trois zones (G-16 § 5)."
  type        = string
  default     = "canadacentral"
  validation {
    condition     = var.region == "canadacentral"
    error_message = "La région principale est canadacentral (P-04 § 1)."
  }
}

variable "region_releve" {
  description = "Région de relève et de sauvegarde : Canada Est (Québec)."
  type        = string
  default     = "canadaeast"
  validation {
    condition     = var.region_releve == "canadaeast"
    error_message = "La région de relève est canadaeast (P-04 § 1)."
  }
}

variable "plage_reseau" {
  description = "Plage du réseau virtuel principal (/16), distincte par palier."
  type        = string
  validation {
    condition     = can(cidrhost(var.plage_reseau, 0)) && endswith(var.plage_reseau, "/16")
    error_message = "Plage CIDR /16 attendue."
  }
}

variable "plage_reseau_releve" {
  description = "Plage du réseau virtuel de relève en Canada Est (/20), disjointe de la plage principale."
  type        = string
  validation {
    condition     = can(cidrhost(var.plage_reseau_releve, 0)) && endswith(var.plage_reseau_releve, "/20")
    error_message = "Plage CIDR /20 attendue."
  }
}

variable "version_kubernetes" {
  description = "Version mineure de Kubernetes de la grappe (le chart exige 1.30 ou plus)."
  type        = string
  validation {
    condition     = can(regex("^1\\.(3[0-9]|[4-9][0-9])$", var.version_kubernetes))
    error_message = "Version mineure 1.30 ou plus attendue (ex. 1.31)."
  }
}

variable "noeuds_application" {
  description = "Groupe de nœuds applicatif : taille et bornes de la mise à l'échelle automatique."
  type = object({
    taille  = string
    minimum = number
    maximum = number
  })
  validation {
    condition     = var.noeuds_application.minimum >= 3 && var.noeuds_application.maximum >= var.noeuds_application.minimum
    error_message = "Au moins trois nœuds, un par zone, et un maximum qui ne descend pas sous le minimum."
  }
}

variable "postgres" {
  description = "Azure Database for PostgreSQL – Flexible Server : référence de calcul, stockage, rétention des sauvegardes."
  type = object({
    sku                = string
    stockage_mo        = number
    retention_jours    = number
    replique_de_releve = bool
  })
  validation {
    condition     = var.postgres.retention_jours >= 7 && var.postgres.retention_jours <= 35
    error_message = "Rétention entre 7 et 35 jours (limite de Flexible Server)."
  }
}

variable "retention_immuable_jours" {
  description = "Rétention verrouillée (WORM) des témoins du journal et des copies de sauvegarde, fixée avec l'organisme."
  type        = number
  validation {
    condition     = var.retention_immuable_jours >= 1
    error_message = "Une copie immuable l'est au moins un jour."
  }
}

variable "retention_journaux_jours" {
  description = "Rétention de l'espace Log Analytics."
  type        = number
  default     = 365
  validation {
    condition     = var.retention_journaux_jours >= 90 && var.retention_journaux_jours <= 730
    error_message = "Entre 90 et 730 jours."
  }
}

variable "groupe_administrateurs_aks" {
  description = "Objet Entra ID du groupe d'exploitation (Québec) administrateur de la grappe, par élévation juste-à-temps. Hors dépôt."
  type        = string
  validation {
    condition     = can(regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$", var.groupe_administrateurs_aks))
    error_message = "Identifiant d'objet Entra ID attendu (GUID en minuscules)."
  }
}

variable "espace_de_noms" {
  description = "Espace de noms du chart Helm : les identités fédérées visent ses comptes de service."
  type        = string
  default     = "telesoin"
}

variable "espace_de_noms_geocodeur" {
  description = "Espace de noms du géocodeur de la cartographie (cartographie.geocodeur.espaceDeNoms du chart)."
  type        = string
  default     = "telesoin-geocodeur"
}

variable "etiquettes" {
  description = "Étiquettes ajoutées à chaque ressource."
  type        = map(string)
  default     = {}
}
