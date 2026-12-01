# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-562-partenaires-au-plan.md
@US-562
Fonctionnalité: PSI — accès en lecture seule des partenaires nommés au plan (US-562, addenda 1 Q18)
  Un partenaire externe se nomme au plan avec son rôle; l'équipe lui ouvre, au besoin, un accès en lecture seule borné
  par une date de fin, limité à ce qui le concerne sauf si la portée et les règles de son type ouvrent le plan
  complet. Refus par défaut.

  Contexte:
    Étant donné le PSI de Louise où l'EÉSAD de la Côte porte « Hygiène assurée » et la Popote roulante « Repas livrés »

  Scénario: CE-01 — le partenaire ne lit que les éléments qui le concernent
    Étant donné l'EÉSAD de la Côte nommée au plan, rôle "Aide à l'hygiène"
    Quand l'équipe ouvre le plan à l'EÉSAD, portée "ELEMENTS_QUI_LE_CONCERNENT", jusqu'au "2027-06-30"
    Alors l'EÉSAD lit, le "2027-03-10", les éléments "Hygiène assurée"

  Scénario: CE-02 — le plan complet, si l'accès le dit et que son type le montre
    Étant donné l'EÉSAD de la Côte nommée au plan, rôle "Aide à l'hygiène"
    Et le type de l'EÉSAD montre le plan complet
    Quand l'équipe ouvre le plan à l'EÉSAD, portée "PLAN_COMPLET", jusqu'au "2027-06-30"
    Alors l'EÉSAD lit, le "2027-03-10", les éléments "Hygiène assurée, Repas livrés"

  Scénario: CE-03 — la règle du type l'emporte sur la portée accordée
    Étant donné l'EÉSAD de la Côte nommée au plan, rôle "Aide à l'hygiène"
    Quand l'équipe ouvre le plan à l'EÉSAD, portée "PLAN_COMPLET", jusqu'au "2027-06-30"
    Alors l'EÉSAD lit, le "2027-03-10", les éléments "Hygiène assurée"

  Scénario: CE-04 — la date de fin ne recule pas et ne dépasse pas un an
    Étant donné l'EÉSAD de la Côte nommée au plan, rôle "Aide à l'hygiène"
    Quand l'équipe ouvre le plan à l'EÉSAD, portée "PLAN_COMPLET", jusqu'au "2027-03-09"
    Alors le geste est refusé : "La fin de l'accès va d'aujourd'hui au 2028-03-09 : un accès se renouvelle au plus tard après 365 jours."

  Scénario: CE-05 — un accès échu ne se lit plus
    Étant donné l'EÉSAD de la Côte nommée au plan, rôle "Aide à l'hygiène"
    Quand l'équipe ouvre le plan à l'EÉSAD, portée "PLAN_COMPLET", jusqu'au "2027-06-30"
    Alors l'accès est "EN_VIGUEUR" le "2027-06-30"
    Et l'accès est "ECHU" le "2027-07-01"
    Et l'EÉSAD ne lit rien le "2027-07-01"

  Scénario: CE-06 — un accès retiré ne se lit plus, et ne se retire qu'une fois
    Étant donné l'EÉSAD de la Côte nommée au plan, rôle "Aide à l'hygiène"
    Et l'équipe ouvre le plan à l'EÉSAD, portée "PLAN_COMPLET", jusqu'au "2027-06-30"
    Quand l'équipe retire l'accès : "Service terminé"
    Alors l'accès est "RETIRE" le "2027-03-10"
    Et l'EÉSAD ne lit rien le "2027-03-10"
    Quand l'équipe retire l'accès : "Encore"
    Alors le geste est refusé : "Cet accès au plan est déjà retiré."

  Scénario: CE-07 — seule la personne-ressource lit le plan
    Étant donné l'EÉSAD de la Côte nommée au plan, rôle "Aide à l'hygiène", personne-ressource "eesad.julie"
    Quand l'équipe ouvre le plan à l'EÉSAD, portée "PLAN_COMPLET", jusqu'au "2027-06-30"
    Alors le compte "eesad.paul" de l'EÉSAD ne lit rien le "2027-03-10"
    Et le compte "eesad.julie" de l'EÉSAD lit le plan le "2027-03-10"

  Scénario: CE-08 — l'usager qui n'admet plus le partage ferme le plan
    Étant donné l'EÉSAD de la Côte nommée au plan, rôle "Aide à l'hygiène"
    Et l'équipe ouvre le plan à l'EÉSAD, portée "PLAN_COMPLET", jusqu'au "2027-06-30"
    Quand Louise n'admet plus le partage avec les partenaires
    Alors l'EÉSAD ne lit rien le "2027-03-10"

  Scénario: CE-09 — un accès ne s'ouvre pas sur une nomination retirée
    Étant donné l'EÉSAD de la Côte nommée au plan, rôle "Aide à l'hygiène"
    Et l'EÉSAD retirée du plan : "Fin du service"
    Quand l'équipe ouvre le plan à l'EÉSAD, portée "PLAN_COMPLET", jusqu'au "2027-06-30"
    Alors le geste est refusé : "Ce partenaire est retiré du plan : nommez-le de nouveau avant de lui ouvrir le plan."

  Scénario: CE-10 — le rôle au plan est documenté
    Quand l'EÉSAD de la Côte est nommée au plan sans rôle
    Alors le geste est refusé : "Nommez le partenaire et son rôle au plan (300 caractères au plus)."
