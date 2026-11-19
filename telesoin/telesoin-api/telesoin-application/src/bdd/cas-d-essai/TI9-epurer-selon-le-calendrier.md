# Cas d'essai — Lot TI 9 : épurer selon le calendrier, gels et calendrier (application)

- **Exigence** : Devis 16.19 (calendriers, gel, épuration, rapports d'exécution); Devis 16.14
  (rétention du journal ≥ 12 mois); Contrat 10.23.06 a) (destruction en cours de contrat, rendre compte).
- **Objet essayé** : `EpurerSelonLeCalendrier.proposer`, `approuver`, `refuser`, `proposerPourLOrdonnanceur`;
  `GererLesGelsDeConservation.gelerLUsager`, `lever`; `GererLeCalendrierDeConservation.consigner`
  (ADR-0036), sur doubles en mémoire.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/conservation/epurer-selon-le-calendrier.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Aucune règle fixée | L'administratrice propose une épuration | Refus « rien n'est échu » | Défaut prudent : rien à proposer |
| CE-02 | Règle 24 mois après l'inscription; un usager inscrit il y a 3 ans | L'administratrice propose | Proposition en attente, un élément | Repérage de l'échu |
| CE-03 | Proposition de « admin.a » | « admin.a » approuve | Accès refusé, rien n'est détruit | Séparation des tâches |
| CE-04 | Proposition de « admin.a » | « admin.b » approuve | Usager détruit par le moteur de destruction; rapport « 1 détruit » | Réutilise `DetruireLesDonnees`, rapport conservé |
| CE-05 | Proposition en attente; gel posé ensuite sur l'usager | « admin.b » approuve | Usager épargné; rapport « 1 épargné » | Le gel est revérifié à l'exécution |
| CE-06 | Proposition en attente | « admin.b » refuse avec motif | Proposition refusée, rien n'est détruit | Aucune destruction sans approbation |
| CE-07 | Personne sans la permission d'approuver | Approuve | Accès refusé | Refus par défaut |
| CE-08 | Proposition en attente | Une seconde proposition | Refus « une proposition attend déjà » | Une seule proposition en attente |
| CE-09 | Règle échue, aucune proposition | L'ordonnanceur passe | Une proposition « ordonnanceur » en attente | Épuration planifiée, approbation humaine |
| CE-10 | Gel actif | Lever sans autorité | Refus | Un gel se lève avec motif et autorité |
