# Cas d'essai — US-483 : la langue de l'interface retenue au profil de la personne

- **Exigence** : Devis 1.2 — l'interface se lit en français ou en anglais; le choix de la personne la suit d'un
  poste à l'autre (ADR-0108, ADR-0120).
- **Objets essayés** : `ChoisirLaLangueDuProfil` (cas d'utilisation), port `DepotPreferencesDeLangue`.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/libelle/langue-preferee-au-profil.feature`.
- **Autres preuves** : `ChoisirLaLangueDuProfilTest`, `LangueDuProfilControllerTest`,
  `PreferenceDeLangueSurPostgresTest` (colonne `compte_utilisateur.langue_preferee`, Liquibase 162),
  Karma `libelles.spec.ts`, `mon-compte.spec.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Une personne sans préférence retenue | Elle consulte sa langue | Aucune préférence; le navigateur décide, le français à défaut | Repli sur le navigateur puis le français |
| CE-02 | Une personne sans préférence retenue | Elle choisit l'anglais | Sa préférence est « en », relue à la connexion suivante | La préférence est retenue au profil |
| CE-03 | Une personne qui préfère l'anglais | Son navigateur demande le français | La langue effective est l'anglais | La préférence du profil prime sur le navigateur |
| CE-04 | Une personne | Elle choisit une langue non livrée (« de ») | Refus : langue non offerte; rien n'est écrit | Seules les langues livrées se choisissent |
| CE-05 | Une personne qui préfère l'anglais | Une autre personne du même établissement consulte sa langue | Aucune préférence | La préférence est celle de la personne seule |
