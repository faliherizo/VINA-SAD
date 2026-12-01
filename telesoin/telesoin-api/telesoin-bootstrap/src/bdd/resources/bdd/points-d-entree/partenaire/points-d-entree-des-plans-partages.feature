# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-562-points-d-entree-des-plans-partages.md
@US-562
Fonctionnalité: Points d'entrée des partenaires nommés au plan et du plan lu au portail (Devis 4.2, 8.2; addenda 1 Q18; US-562)
  L'équipe nomme des partenaires externes au PSI et leur ouvre le plan en lecture seule; le partenaire le lit depuis
  son portail, sans pouvoir l'écrire ni lire rien d'autre du dossier, dans la vraie base : refus par défaut,
  cloisonnement entre établissements et entre partenaires, lectures journalisées.

  Contexte:
    Étant donné un établissement neuf où le PSI de Louise confie « Hygiène assurée » à l'EÉSAD de la Côte, où Julie est rattachée

  Scénario: CE-01 — GET des partenaires du plan
    Quand l'intervenante appelle les plans partagés en GET "/api/partenaires-des-plans/usagers/{louise}/plans/{psi}"
    Alors les plans partagés répondent 200
    Et la réponse des plans partagés contient "EÉSAD de la Côte"
    Quand Julie appelle les plans partagés en GET "/api/partenaires-des-plans/usagers/{louise}/plans/{psi}"
    Alors les plans partagés répondent 403

  Scénario: CE-02 — POST d'une nomination au plan
    Quand l'intervenante appelle les plans partagés en POST "/api/partenaires-des-plans/usagers/{louise}/plans/{psi}" avec "{\"partenaire\":\"{eesad}\",\"role\":\"Aide à l'hygiène\"}"
    Alors les plans partagés répondent 201
    Et la réponse des plans partagés contient "Aide à l'hygiène"
    Quand le pilotage appelle les plans partagés en POST "/api/partenaires-des-plans/usagers/{louise}/plans/{psi}" avec "{\"partenaire\":\"{autre}\",\"role\":\"Rôle\"}"
    Alors les plans partagés répondent 403
    Quand l'intervenante appelle les plans partagés en POST "/api/partenaires-des-plans/usagers/{louise}/plans/{psi}" avec "{pas du json"
    Alors les plans partagés répondent 400

  Scénario: CE-03 — un plan d'un type non intersectoriel ne nomme aucun partenaire
    Quand l'intervenante appelle les plans partagés en POST "/api/partenaires-des-plans/usagers/{louise}/plans/{pi}" avec "{\"partenaire\":\"{eesad}\",\"role\":\"Rôle\"}"
    Alors les plans partagés répondent 422
    Et la réponse des plans partagés contient "n'engage pas de partenaire hors de l'établissement"

  Scénario: CE-04 — POST d'un accès en lecture seule, borné par une date de fin
    Étant donné l'EÉSAD de la Côte nommée au PSI
    Quand l'intervenante appelle les plans partagés en POST "/api/partenaires-des-plans/usagers/{louise}/plans/{psi}/nominations/{nomination}/acces" avec "{\"portee\":\"ELEMENTS_QUI_LE_CONCERNENT\",\"jusquAu\":\"{dans-deux-ans}\"}"
    Alors les plans partagés répondent 422
    Quand l'intervenante appelle les plans partagés en POST "/api/partenaires-des-plans/usagers/{louise}/plans/{psi}/nominations/{nomination}/acces" avec "{\"portee\":\"ELEMENTS_QUI_LE_CONCERNENT\",\"jusquAu\":\"{dans-un-mois}\"}"
    Alors les plans partagés répondent 201
    Et la réponse des plans partagés contient "EN_VIGUEUR"

  Scénario: CE-05 — Julie lit le plan en lecture seule, ses éléments seulement
    Étant donné le PSI ouvert à l'EÉSAD de la Côte, portée "ELEMENTS_QUI_LE_CONCERNENT"
    Quand Julie appelle les plans partagés en GET "/api/portail-partenaire/plans"
    Alors les plans partagés répondent 200
    Et la réponse des plans partagés contient "PSI de Louise"
    Quand Julie appelle les plans partagés en GET "/api/portail-partenaire/plans/{acces}"
    Alors les plans partagés répondent 200
    Et la réponse des plans partagés contient "Hygiène assurée"
    Et la réponse des plans partagés ne contient pas "Repas livrés"

  Scénario: CE-06 — aucune écriture au portail, rien d'autre du dossier
    Étant donné le PSI ouvert à l'EÉSAD de la Côte, portée "PLAN_COMPLET"
    Quand Julie appelle les plans partagés en POST "/api/portail-partenaire/plans/{acces}" avec "{\"titre\":\"Réécrit\"}"
    Alors les plans partagés sont refusés
    Quand Julie appelle les plans partagés en PUT "/api/portail-partenaire/plans/{acces}" avec "{\"titre\":\"Réécrit\"}"
    Alors les plans partagés sont refusés
    Quand Julie appelle les plans partagés en DELETE "/api/portail-partenaire/plans/{acces}"
    Alors les plans partagés sont refusés
    Quand Julie appelle les plans partagés en POST "/api/plans-d-intervention/usagers/{louise}/{psi}/versions" avec "{\"versionLue\":1,\"contenu\":{\"enVigueurLe\":\"{aujourdhui}\",\"motif\":\"Réécrit\",\"elements\":[{\"problematique\":\"Réécrit\",\"objectif\":\"Réécrit\",\"moyens\":\"Réécrit\",\"etat\":\"ACTIF\",\"responsables\":[{\"nature\":\"PARTENAIRE\",\"libelle\":\"EÉSAD de la Côte\"}]}]}}"
    Alors les plans partagés répondent 403
    Quand Julie appelle les plans partagés en GET "/api/plans-d-intervention/usagers/{louise}/{psi}"
    Alors les plans partagés répondent 403
    Et le PSI de Louise n'a toujours qu'une version

  Scénario: CE-07 — un autre partenaire ne trouve rien
    Étant donné le PSI ouvert à l'EÉSAD de la Côte, portée "PLAN_COMPLET"
    Quand Paul appelle les plans partagés en GET "/api/portail-partenaire/plans"
    Alors les plans partagés répondent 200
    Et la réponse des plans partagés ne contient pas "PSI de Louise"
    Quand Paul appelle les plans partagés en GET "/api/portail-partenaire/plans/{acces}"
    Alors les plans partagés répondent 404
    Quand Paul appelle les plans partagés en GET "/api/portail-partenaire/plans/{inconnu}"
    Alors les plans partagés répondent 404

  Scénario: CE-08 — un autre établissement ne voit pas le plan
    Quand l'intervenante d'un autre établissement appelle les plans partagés en GET "/api/partenaires-des-plans/usagers/{louise}/plans/{psi}"
    Alors les plans partagés répondent 404

  Scénario: CE-09 — la lecture de Julie est journalisée et visible à l'établissement
    Étant donné le PSI ouvert à l'EÉSAD de la Côte, portée "PLAN_COMPLET"
    Et Julie a lu le plan
    Quand l'intervenante appelle les plans partagés en GET "/api/partenaires-des-plans/usagers/{louise}/plans/{psi}"
    Alors les plans partagés répondent 200
    Et la réponse des plans partagés contient "{julie}"
    Et le journal porte "CONSULTER_UN_PLAN_PARTAGE" par Julie
    Et la lecture de Julie est consignée au plan de Louise

  Scénario: CE-10 — un accès retiré ferme le plan
    Étant donné le PSI ouvert à l'EÉSAD de la Côte, portée "PLAN_COMPLET"
    Quand l'intervenante appelle les plans partagés en POST "/api/partenaires-des-plans/usagers/{louise}/plans/{psi}/acces/{acces}/retrait" avec "{\"motif\":\"Service terminé\"}"
    Alors les plans partagés répondent 200
    Et la réponse des plans partagés contient "RETIRE"
    Quand Julie appelle les plans partagés en GET "/api/portail-partenaire/plans/{acces}"
    Alors les plans partagés répondent 404

  Scénario: CE-11 — un type qui n'ouvre plus les plans partagés ferme le portail des plans
    Étant donné le PSI ouvert à l'EÉSAD de la Côte, portée "PLAN_COMPLET"
    Et le type EÉSAD n'ouvre plus que les orientations
    Quand Julie appelle les plans partagés en GET "/api/portail-partenaire/plans"
    Alors les plans partagés répondent 403
