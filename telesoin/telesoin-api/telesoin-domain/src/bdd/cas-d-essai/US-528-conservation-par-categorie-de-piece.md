# Cas d'essai — US-528 : la conservation par catégorie de pièce jointe l'emporte sur celle du dossier

- **Exigence** : Devis 3.7 — joindre au dossier des documents, photos et médias, **selon les droits et règles de
  conservation établies par l'établissement**; Devis 16.19 (calendrier par type de document).
- **Objets essayés** : `RepereurDEcheances` (via `PiecesQuiRetiennentLeDossier`), `CategorieDeConservation`,
  `CalendrierDeConservation`, `GelDeConservation` (domaine) — ADR-0138, sur l'épuration par catégorie d'ADR-0091.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/conservation/conservation-par-categorie-de-piece.feature`.
- **Autres preuves** : `ConservationParCategorieDePieceTest` (CE-01 à CE-11), `EpurationDesPiecesTest` (ADR-0091),
  `ConservationApplicationTest` › catégorie qui l'emporte, Karma `conservation.spec.ts`, e2e `conservation.spec.ts`.

Défaut : aucune règle par catégorie — les pièces suivent le dossier, comme avant. Une règle est **fixée** si elle dit
une durée en mois ou une conservation permanente; une règle « à fixer » ne retient rien (et n'épure rien, ADR-0091).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Dossier à 24 mois après l'inscription (2015); aucune catégorie de pièces; une photo de 2026 | On repère l'échu | Le dossier est proposé à la destruction | Défaut : les pièces suivent le dossier |
| CE-02 | Même dossier; catégorie « Photos » (PHOTO_CLINIQUE) à 120 mois après le dépôt; une photo de 2022 | On repère l'échu | Le dossier n'est pas proposé; la raison dit « la règle de la catégorie l'emporte sur celle du dossier » | La règle fixée de la catégorie l'emporte |
| CE-03 | Même catégorie à 12 mois; une photo de 2024 | On repère l'échu | Le dossier est proposé; la photo, échue, est proposée seule (ADR-0091) | Une pièce échue ne retient rien |
| CE-04 | Catégorie en conservation permanente; une photo de 2015 | On repère l'échu | Le dossier n'est pas proposé | Une conservation permanente retient toujours |
| CE-05 | Catégorie à fixer; une photo de 2026 | On repère l'échu | Le dossier est proposé | Une règle à fixer n'est pas fixée |
| CE-06 | Catégorie à fixer, gelée; une photo de 2015 | On repère l'échu | Le dossier n'est pas proposé | Le gel d'une catégorie de pièces est respecté |
| CE-07 | Dossier à 24 mois, puis archiver; catégorie permanente; une photo de 2026 | On repère l'échu | Le dossier est proposé à l'archivage | L'archivage, qui conserve les pièces, n'est pas retenu |
