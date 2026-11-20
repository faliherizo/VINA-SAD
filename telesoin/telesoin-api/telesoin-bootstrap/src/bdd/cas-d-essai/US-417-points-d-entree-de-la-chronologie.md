# Cas d'essai — US-417 (lot B2) : points d'entrée de la chronologie et de l'historique du dossier

- **Exigences** : Devis 3.6 et 3.4; FONC-T01; ADR-0031.
- **Objet essayé** : `GET /api/registre-usagers/{identifiant}/dossier/chronologie` et
  `GET /api/registre-usagers/{identifiant}/dossier/historique` (ADR-0042), application démarrée, PostgreSQL
  réel.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/chronologie/points-d-entree-de-la-chronologie.feature`.

Chaque scénario crée son établissement. L'identité passe par les en-têtes du profil `test-postgres`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Un usager suivi avec une note d'intervention consignée | `GET …/dossier/chronologie` par un intervenant | 200; la note dans la page, la rubrique « Note d'intervention » offerte | Succès, données lues dans leur source |
| CE-02 | Le même usager | `GET …/dossier/chronologie?du=2026-11-20&au=2026-11-01` | 422, la période est nommée | Validation des filtres |
| CE-03 | Le même usager | `GET …/dossier/chronologie?rubriques=INCONNUE` | 422 | Rubrique validée |
| CE-04 | Une personne sans la permission de la chronologie (rôle « Parc d'appareils ») | `GET …/dossier/chronologie` | 403 | Permission exigée |
| CE-05 | Un usager inexistant dans l'établissement | `GET …/dossier/chronologie` | 404 | Usager de l'établissement |
| CE-06 | La fiche de l'usager modifiée | `GET …/dossier/historique` par un intervenant | 200; la version de la fiche, son auteur, son instant et le champ changé | Historique des modifications |
| CE-07 | Le même usager | `GET …/dossier/historique?du=2026-11-20&au=2026-11-01` | 422 | Validation des filtres |
| CE-08 | Une personne sans la permission | `GET …/dossier/historique` | 403 | Permission exigée |
| CE-09 | Un usager inexistant | `GET …/dossier/historique` | 404 | Usager de l'établissement |
| CE-10 | Une lecture réussie de la chronologie | Lire le journal de l'établissement | L'acte « CONSULTER_LA_CHRONOLOGIE_DU_DOSSIER », l'usager nommé | Lecture journalisée |
