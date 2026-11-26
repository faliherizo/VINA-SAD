# Cas d'essai — US-490 : refus du domaine dans la langue choisie, par clé

- **Exigence** : Devis 1.2 — l'interface servie en anglais ne montre pas, sans l'annoncer, de texte français
  (ADR-0123; WCAG 3.1.2).
- **Objets essayés** : `MotifDeRefus`, `ParametreDeRefus` (domaine), `GestionnaireErreurs`, fichiers
  `i18n/refus_fr.properties` et `refus_en.properties`.
- **Fonctionnalité** : `src/bdd/resources/bdd/infrastructure/web/refus-du-domaine-par-cle.feature`.
- **Autres preuves** : `MotifDeRefusTest`, `GestionnaireErreursTest`, `RefusDuDomaineArchitectureTest` (plafond des
  refus sans clé, gabarit français mot pour mot, traduction anglaise).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Requête en anglais | Le domaine refuse par une clé traduite (« L'identifiant d'usager est obligatoire. ») | Détail en anglais, `langue` = `en` | Refus du domaine traduit à la frontière |
| CE-02 | Requête en français | Le même refus | Détail français inchangé, `langue` = `fr` | Texte français conservé |
| CE-03 | Requête en anglais | Le domaine refuse sans clé | Détail français, `langue` = `fr` | Refus restant annoncé en français |
