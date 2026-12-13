# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-629-groupes-du-fournisseur-proposent-des-roles.md
Fonctionnalité: Les groupes du fournisseur d'identités proposent des rôles (Devis 18.8, 18.1, 18.12; ADR-0249; US-629)
  Un groupe Entra ID ne donne jamais un rôle. À la première connexion, les groupes du jeton proposent les rôles que
  l'administration a mis en correspondance; elle confirme ou refuse chaque proposition.

  Contexte:
    Étant donné le groupe "Infirmières SAD" mis en correspondance avec le rôle "SAD"

  Scénario: CE-01 — un groupe propose, il n'attribue pas
    Quand "inf.tremblay" se connecte pour la première fois, membre de "Infirmières SAD" et de "Sans correspondance"
    Alors une seule proposition attend : "SAD" pour "inf.tremblay"
    Et "inf.tremblay" ne détient aucun rôle personnalisé

  Scénario: CE-02 — pas de doublon
    Quand "inf.tremblay" se connecte pour la première fois, membre de "Infirmières SAD" et de "Sans correspondance"
    Et "inf.tremblay" se connecte pour la première fois, membre de "Infirmières SAD" et de "Sans correspondance"
    Alors une seule proposition attend : "SAD" pour "inf.tremblay"

  Scénario: CE-03 — la confirmation attribue
    Quand "inf.tremblay" se connecte pour la première fois, membre de "Infirmières SAD" et de "Sans correspondance"
    Et l'administration confirme la proposition de "inf.tremblay"
    Alors "inf.tremblay" détient le rôle "SAD"
    Et aucune proposition n'attend

  Scénario: CE-04 — le refus n'attribue rien
    Quand "inf.tremblay" se connecte pour la première fois, membre de "Infirmières SAD" et de "Sans correspondance"
    Et l'administration refuse la proposition de "inf.tremblay"
    Alors "inf.tremblay" ne détient aucun rôle personnalisé
    Et aucune proposition n'attend

  Scénario: CE-05 — jamais à soi-même
    Quand "adm.roy" se connecte pour la première fois, membre de "Infirmières SAD" et de "Sans correspondance"
    Et l'administration confirme la proposition de "adm.roy"
    Alors la décision est refusée comme rôle invalide
    Et une seule proposition attend : "SAD" pour "adm.roy"

  Scénario: CE-06 — seuls les rôles personnalisés se proposent
    Quand l'administration fait correspondre le groupe "Tous" au rôle de départ
    Alors la décision est refusée comme rôle invalide
