# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-422-service-rendu-correction-et-rapprochement.md
Fonctionnalité: Service rendu, correction approuvée et rapprochement (Devis 7.1 à 7.5, US-422)
  Ce qu'on affirme d'un service planifié se constate, se justifie selon la règle de l'établissement, se
  corrige par une version qu'une autre personne approuve, et se rapproche de ce qui était autorisé et
  planifié.

  Scénario: CE-01 — un service réalisé dit quand, combien de temps et où
    Quand un service "REALISE" est constaté de 09:00 à 09:50, 50 minutes, à "Domicile"
    Alors le constat est accepté

  Scénario: CE-02 — un service réalisé sans période est refusé
    Quand un service "REALISE" est constaté sans période
    Alors il est refusé avec le message "même en partie"

  Scénario: CE-03 — un service qui n'a pas eu lieu ne porte pas de période
    Quand un service "NON_REALISE" est constaté de 09:00 à 09:50, 50 minutes, à "Domicile"
    Alors il est refusé avec le message "n'a pas eu lieu"

  Scénario: CE-04 — ce qui n'est pas entièrement réalisé se justifie, par défaut
    Étant donné un service "REFUSE" constaté sans motif
    Quand la justification est vérifiée selon la règle par défaut
    Alors il est refusé avec le message "choisissez le motif"

  Scénario: CE-05 — la règle de l'établissement peut ne rien exiger
    Étant donné un service "REPORTE" constaté sans motif
    Quand la justification est vérifiée selon une règle qui n'exige rien pour "REPORTE"
    Alors la justification est acceptée

  Scénario: CE-06 — on ne décide pas de sa propre correction
    Étant donné un service confirmé par "inf.tremblay"
    Et une correction proposée par "inf.tremblay"
    Quand "inf.tremblay" approuve la correction
    Alors il est refusé avec le message "propre correction"

  Scénario: CE-07 — une correction approuvée remplace la confirmation
    Étant donné un service confirmé par "inf.tremblay"
    Et une correction proposée par "inf.tremblay"
    Quand "pilote.roy" approuve la correction
    Alors la correction est en vigueur et la confirmation est remplacée

  Scénario: CE-08 — un refus se motive
    Étant donné un service confirmé par "inf.tremblay"
    Et une correction proposée par "inf.tremblay"
    Quand "pilote.roy" refuse la correction sans motif
    Alors il est refusé avec le message "pourquoi"

  Plan du scénario: CE-09 à CE-11 — chaque écart du rapprochement
    Étant donné une occurrence passée de 60 minutes auprès d'un usager
    Et <autorisation>
    Et <rendu>
    Quand le rapprochement est fait avec une tolérance de 15 minutes
    Alors les écarts sont "<ecarts>"

    Exemples:
      | autorisation                       | rendu                             | ecarts                       |
      | une autorisation accordée          | aucun service confirmé            | NON_CONFIRME                 |
      | une autorisation accordée          | un service réalisé en 40 minutes  | DUREE_DIFFERENTE_DU_PLANIFIE |
      | aucune autorisation accordée       | un service réalisé en 60 minutes  | SANS_AUTORISATION            |
