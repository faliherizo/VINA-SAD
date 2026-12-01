# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-566-formulaires-de-depart-du-sad.md
Fonctionnalité: Formulaires de départ « Risques à domicile » et « Équipements remis » (Devis 3.5 et 4.9; ADR-0180)
  Le pilotage part du formulaire que l'organisme utilise déjà, l'ajuste, puis le publie pour l'intervenante : la
  sécurité des intervenants au domicile (Q26) et les équipements, aides et fournitures remis, sans inventaire (Q29).

  Scénario: CE-01 — « Risques à domicile » reprend ce que documente l'organisme
    Étant donné un brouillon de formulaire vide
    Quand on y insère la série "RISQUES-DOMICILE"
    Alors le formulaire pose, dans l'ordre, "DATE_EVALUATION, RISQUES_PRESENTS, VISITE_A_DEUX, ANIMAUX, CONSIGNES_ACCES, PRECAUTIONS"

  Scénario: CE-02 — « Équipements remis » consigne la remise, non un inventaire
    Étant donné un brouillon de formulaire vide
    Quand on y insère la série "EQUIPEMENTS-REMIS"
    Alors le formulaire pose, dans l'ordre, "NATURE, DESIGNATION, QUANTITE, DATE_REMISE, MODALITE, RETOUR_PREVU, CONSIGNES_UTILISATION"

  Scénario: CE-03 — destiné à l'usager, il ne se publie pas
    Étant donné un brouillon de formulaire vide
    Quand on y insère la série "RISQUES-DOMICILE"
    Et on le publie
    Alors la publication est refusée : "destinez-le à l'intervenant"

  Scénario: CE-04 — destiné à l'intervenant, il se publie
    Étant donné un brouillon de formulaire vide
    Quand on y insère la série "EQUIPEMENTS-REMIS"
    Et on le destine à l'intervenant
    Et on le publie
    Alors la version 1 est publiée pour l'intervenant
