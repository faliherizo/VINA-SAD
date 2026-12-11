# Cas d'essai — US-618 : détail des indicateurs des autres rapports et des tuiles

- **Exigence** : Devis, critère 11.2 — « chaque indicateur d'un rapport ou d'un tableau de bord s'ouvre sur les
  éléments qui le composent ». Revue finale 2026-12-10 : seuls « Délais des demandes » et « Usagers en attente »
  l'offraient; les six autres rapports et les tuiles des tableaux de bord ne l'offraient pas.
- **Objets essayés** : `ForerUnIndicateur.detail` (rapports, inscription des sources `SourceDuDetail` dans le
  `CatalogueDesDetails`), `ForerUneTuile.detail` (tuiles, `PointAForer`), ADR-0220.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/analytique/detail-des-indicateurs.feature`.
- **Autres preuves** : `CatalogueDesDetailsTest`, `PointAForerTest`, `AffichageEtVuesDesRapportsTest`,
  `IndicateursDAttenteTest` (domaine); `VuesEtDetailDesRapportsTest`, `TableauxDeBordTest` (application);
  `DetailDesIndicateursJdbcTest`, `TableauxDeBordControllerTest` (infrastructure);
  `DetailDesIndicateursSurPostgresTest` (PostgreSQL réel : portée d'équipe, cloisonnement, pseudonymisation);
  Karma `graphique-analytique.spec.ts`, `tableaux-de-bord.spec.ts`, `rapports.spec.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Alertes urgentes de Louise (équipe Est) et de Paul (équipe Sud); la pilote ne lit les alertes que de l'équipe Est | Elle ouvre le détail de la ligne « URGENTE » du rapport des alertes | Une seule alerte : celle de Louise, nommée, avec le lien vers son dossier | Le détail suit la portée d'équipe du droit de ses données |
| CE-02 | La pilote a le droit de détail, mais pas `telesurveillance.alertes.consulter` | Elle ouvre le détail des alertes | Refus nommant `telesurveillance.alertes.consulter`; rien n'est lu | Le droit du détail ne contourne pas le droit des données |
| CE-03 | Un oxymètre attribué au parc | La pilote ouvre le détail « OXYMETRE · ATTRIBUE » du rapport du parc | Le numéro de série et le modèle, sans colonne usager ni lien | Un détail non nominatif ne nomme personne |
| CE-04 | Le rapport d'utilisation n'a pas de source de détail inscrite | La pilote ouvre son détail | Refus : « n'offre pas de détail » | Seul un détail inscrit s'ouvre (ouvert à l'extension) |
| CE-05 | Une tuile « Par état » des demandes | Le pilote ouvre le détail du groupe « RECUE » | La vue pseudonymisée « demandes » est lue, filtrée sur `etat = RECUE`, dans l'établissement du pilote, au plus 500 lignes | Le détail d'une tuile reste pseudonymisé et cloisonné |
| CE-06 | La même tuile en anneau, avec sa part « autres » | Le pilote ouvre le détail de la part « autres » | Refus : « La part « autres » réunit plusieurs groupes »; rien n'est lu | Une part qui réunit plusieurs groupes ne se détaille pas |
| CE-07 | La même tuile | Une intervenante sans le droit de construire ouvre un détail | Refus nommant `rapports.analytique.construire`; rien n'est lu | Le détail d'une tuile exige les droits de la tuile |
