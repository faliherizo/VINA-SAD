# Cas d'essai — US-491 : valeurs codées exposées dans la langue choisie

- **Exigence** : Devis 1.2 — les valeurs que le serveur rédige hors référentiels suivent la langue de la requête
  (ADR-0123).
- **Objets essayés** : `LibellesDesValeurs`, fichiers `i18n/valeurs_fr.properties` et `valeurs_en.properties`;
  points d'entrée `GET /api/objets-connectes/contrat-d-integration`, catalogue et banc d'essai des appareils,
  `GET /api/questionnaires/types-de-question`.
- **Fonctionnalité** : `src/bdd/resources/bdd/infrastructure/web/valeurs-codees-dans-la-langue-choisie.feature`.
- **Autres preuves** : `LibellesDesValeursTest` (fichier français mot pour mot avec le domaine, chaque constante
  traduite).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Requête en anglais | Lire le libellé de la famille « Balance » | « Scale » | Valeur traduite |
| CE-02 | Requête en français | Le même | « Balance » | Libellé du domaine conservé |
| CE-03 | Requête en anglais | Lire une valeur que le fichier ne traduit pas | Le libellé français du domaine | Repli sur le français |
