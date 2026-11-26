# Cas d'essai — US-484 : l'écran de connexion dans la langue choisie, sans session

- **Exigence** : Devis 1.2 — l'interface se lit en français ou en anglais, dès l'écran de connexion (ADR-0120).
- **Objets essayés** : `GererLesLibellesDeLInterface.avantConnexion` (cas d'utilisation), point d'entrée anonyme
  `GET /api/interface/libelles/connexion`.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/libelle/connexion-traduite.feature`.
- **Autres preuves** : `GererLesLibellesDeLInterfaceTest`, `LibellesDeLInterfaceControllerTest`, essai de sécurité
  `LibellesSurPostgresTest.avantConnexionSansFuite`, `FonctionsOffertesArchitectureTest`, Karma `connexion.spec.ts`,
  `libelles.spec.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Libellés livrés de la connexion en français et en anglais | Une personne non connectée demande l'anglais | Les libellés anglais de la connexion | La connexion est servie en anglais |
| CE-02 | Une clé de la connexion non traduite | Une personne non connectée demande l'anglais | La valeur française | Repli sur le français |
| CE-03 | L'établissement a renommé un libellé de la connexion | Une personne non connectée lit la connexion | La valeur livrée, non la surcharge | Aucune surcharge d'établissement sans session |
| CE-04 | Des libellés d'autres écrans (menus) | Une personne non connectée lit la connexion | Aucun libellé hors de l'écran de connexion | Aucune fuite au-delà de l'écran public |
| CE-05 | Sans session | Lire tous les libellés (`/api/interface/libelles`) | 401 | Le reste demeure fermé (essai de sécurité, PostgreSQL) |
