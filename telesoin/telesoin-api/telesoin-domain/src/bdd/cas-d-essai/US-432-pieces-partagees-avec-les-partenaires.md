# Cas d'essai — US-432 : les pièces jointes ouvertes aux partenaires

- **Exigence** : Devis 8.2 — portail partenaire sécurisé donnant accès aux seules informations nécessaires; Devis 8.4
  — échanges bidirectionnels avec les partenaires autorisés, pièces jointes comprises.
- **Objets essayés** : `PartageDePiece` (domaine); `PartagerLesPieces` (application) — ADR-0080.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/partenaire/pieces-partagees-avec-les-partenaires.feature`.
- **Autres preuves** : `PartageDePieceTest`, `PartenairesApplicationTest` › pièces jointes ouvertes au partenaire,
  `PiecesDuDossierPourLesPartenairesTest`, `PartagesDePiecesSurPostgresTest`, `DestructionSurPostgresTest`, Karma
  `pieces-partagees.spec.ts`, e2e `partenaires.spec.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Pièce ouverte sur un mandat en cours, usager consentant | Le partenaire mandaté lit | Lisible | 8.2 : le partenaire lit ce que l'équipe lui ouvre |
| CE-02 | Même pièce | L'usager retire son consentement au partage | Illisible | 8.2 : le consentement de l'usager commande |
| CE-03 | Même pièce | Le mandat prend fin | Illisible | 8.2 : seulement pour la durée du mandat |
| CE-04 | Même pièce | Un autre partenaire lit | Illisible | 8.2 : seul le partenaire mandaté |
| CE-05 | Même pièce | L'équipe retire le partage, motivé | Illisible | 8.4 : le partage se retire |
| CE-06 | Partage retiré | Le retirer encore | Refus | Un retrait ne se consigne qu'une fois |
