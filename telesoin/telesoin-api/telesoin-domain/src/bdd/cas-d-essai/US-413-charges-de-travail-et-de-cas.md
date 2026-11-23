# Cas d'essai — US-413 : charges de travail et charges de cas (domaine)

- **Exigences** : Devis 5.9 — « visualiser la charge de travail d'une équipe et de chacun de ses intervenants
  selon une période définie, un territoire, le type d'activité et le nombre d'heures directes avec l'usager »;
  5.10 — « gestion des charges de cas selon le programme, le territoire et les paramètres disponibles ».
- **Objets essayés** : `ChargeDeTravail.calculer`, `AttributionDeCas` (attribuer, exigerCompatibleAvec,
  terminer, estActiveLe), `ChargeDeLIntervenant` (ADR-0045).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/charge/charges-de-travail-et-de-cas.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Visite de 60 min assignée à inf.a, rendue en 45 min; coordination de 30 min non assignée | Calculer la charge de l'équipe | Équipe : 90 planifiées, 45 réalisées; non assignées : 30; inf.a : 60 / 45 | 5.9 : planifié contre réalisé, par équipe et par intervenant |
| CE-02 | Intervention conjointe de 60 min, inf.a et inf.b | Calculer | Équipe : 60; inf.a : 60; inf.b : 60 | 5.9 : l'équipe compte l'activité une fois, chaque intervenant la sienne |
| CE-03 | Visite annulée à la planification, jamais rendue | Calculer | Rien ne compte | 5.9 : une occurrence annulée n'est pas une charge |
| CE-04 | Membre inf.c sans activité | Calculer | inf.c a sa ligne, à zéro | 5.9 : une charge nulle se voit |
| CE-05 | Louise attribuée à inf.a comme pivot | Attribuer Louise à inf.b comme pivot | Refus : « un titulaire à la fois » | 5.10 : un rôle exclusif n'a qu'un titulaire |
| CE-06 | Louise attribuée à inf.a comme professionnelle | Attribuer Louise à inf.b comme professionnel | Acceptée | 5.10 : un rôle partagé se cumule |
| CE-07 | Attribution du 1er mars | La terminer le 15 mars | Active le 14, plus le 15 | 5.10 : historique daté, fin exclue |
| CE-08 | Attribution à compter de demain | Attribuer | Refus : « au plus tard aujourd'hui » | 5.10 : une charge ne compte pas ce qui n'a pas commencé |
| CE-09 | 32 usagers, cible de 25 | Comparer à la cible | Dépassement de 7, 128 % | 5.10 : la charge se compare au paramètre « charge de cas cible » |
| CE-10 | 12 usagers, aucune cible fixée (0) | Comparer à la cible | Ni dépassement ni place libre | 5.10 : aucune cible n'est inventée |
| CE-11 | Visite de 60 min rendue en 45 et coordination de 30 min rendue en 30, toutes deux à inf.a; seul le mode visite est direct | Calculer | inf.a : 90 / 75, dont direct 60 / 45; équipe : direct 60 / 45 | 5.9 : heures directes avec l'usager, selon l'attribut « direct » du mode (ADR-0068) |
