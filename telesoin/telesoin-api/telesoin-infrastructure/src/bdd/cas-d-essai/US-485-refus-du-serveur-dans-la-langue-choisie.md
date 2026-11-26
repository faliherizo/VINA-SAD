# Cas d'essai — US-485 : refus et valeurs du serveur dans la langue choisie

- **Exigence** : Devis 1.2 — l'interface servie en anglais ne montre pas, sans l'annoncer, de texte français
  (ADR-0121; WCAG 3.1.2).
- **Objets essayés** : `GestionnaireErreurs` (titres et refus qu'il rédige, propriété `langue`), fichiers
  `i18n/refus_fr.properties` et `refus_en.properties`.
- **Fonctionnalité** : `src/bdd/resources/bdd/infrastructure/web/refus-dans-la-langue-choisie.feature`.
- **Autres preuves** : `GestionnaireErreursTest`, Karma `intercepteurs.spec.ts` (`Accept-Language` joint à chaque
  requête), `refus-du-serveur.spec.ts` (langue déclarée, phrase qui cite un refus), `service-export-du-dossier.spec.ts`;
  référentiels déjà rendus selon `Accept-Language` (`ReferentielsSurPostgresTest`).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Requête en anglais | Le cadre de sécurité refuse | Titre et détail en anglais, `langue` = `en` | Refus rédigés par le serveur traduits |
| CE-02 | Requête en anglais | Le domaine refuse (« La date est passée. ») | Titre en anglais, détail en français, `langue` = `fr` | Refus du domaine annoncés en français |
| CE-03 | Requête sans langue, ou dans une langue non livrée | Le cadre de sécurité refuse | Titre et détail en français, `langue` = `fr` | Repli sur le français |
| CE-04 | Page anglaise, refus français cité dans une phrase traduite | La phrase s'affiche | Le refus est annoncé `lang="fr"`, le reste dans la langue de l'écran | WCAG 3.1.2 (Karma) |
