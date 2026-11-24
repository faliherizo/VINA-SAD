# Cas d'essai — US-442 : l'épuration des pièces jointes d'une catégorie documentaire

- **Exigence** : Devis 16.19 — appliquer les calendriers approuvés de conservation, gel et épuration **par type
  de donnée ou document**, avec rapports d'exécution.
- **Objets essayés** : `CategorieDeConservation`, `RepereurDEcheances` (via `PiecesEchues`), `ElementDEpuration`,
  `EpurationApprouvee`, `RapportDEpuration` (domaine); `CibleDeLaDestruction` — ADR-0091.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/conservation/epuration-des-pieces-par-categorie.feature`.
- **Autres preuves** : `EpurationDesPiecesTest`, `DestructionTest` › cible et attestation des pièces,
  `ConservationApplicationTest` › pièces jointes, `DestructionApplicationTest` › pièces sur approbation,
  `DestructionInfrastructureTest` › pièces jointes nommées, `EpurationDesPiecesSurPostgresTest`,
  `DestructionSurPostgresTest`, contrat `ContratDeLEntrepotDeDocuments`, Karma `conservation.spec.ts`, e2e
  `conservation.spec.ts` (écrit, non exécuté).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Catégorie « Photos cliniques » visant la catégorie documentaire PHOTO_CLINIQUE, à fixer; une photo de 2000 | On repère l'échu | Aucune pièce proposée; la raison dit « À fixer » | Rien n'est détruit sans durée fixée |
| CE-02 | Même catégorie à 24 mois après le dépôt; une photo déposée le 2024-11-18 et une le 2024-11-19 (nous sommes le 2026-11-19) | On repère l'échu | Une pièce échue pour l'usager, seuil 2024-11-19 | Seule la pièce déposée avant le seuil est échue |
| CE-03 | Même règle; une lettre (autre catégorie documentaire) déposée en 2000 | On repère l'échu | Aucune pièce proposée | La granularité tient : seule la catégorie visée s'épure |
| CE-04 | Même règle; une photo de 2020; un gel posé sur l'usager | On repère l'échu | Aucune pièce proposée; la raison dit « retenue(s) par un gel » | Le gel d'un usager retient ses pièces |
| CE-05 | Même règle; une photo de 2020; un gel posé sur la catégorie des photos | On repère l'échu | Aucune pièce proposée | Le gel d'une catégorie retient toutes ses pièces |
| CE-06 | Catégorie des pièces qui ne désigne aucune catégorie documentaire | On repère l'échu | La raison dit « ne désigne aucune catégorie de pièce jointe » | Rien n'est inventé : ce qui n'est pas désigné n'est pas épuré |
| CE-07 | Proposition des photos d'un usager, approuvée par une autre personne | On lit l'approbation | Elle ouvre l'effacement de ses pièces, pas la destruction de son dossier | Une approbation n'ouvre que ce qu'elle vise |
| CE-08 | Une destruction ciblée de pièces jointes | Elle ne nomme aucune pièce | Refus | Une destruction de pièces nomme chacune de ses pièces |
| CE-09 | Deux photos effacées par une épuration approuvée | Le rapport est établi | Le résultat est « Détruit » et nomme les deux pièces | Le rapport d'exécution liste les éléments effacés |
