# Cas d'essai — US-489 : version anglaise facultative d'une note de version

- **Exigence** : Devis 1.2 et 15.3 (ADR-0122, ADR-0038; Liquibase 163).
- **Objets essayés** : `NouveautesController.VueNoteDeVersion` (choix de la langue servie).
- **Fonctionnalité** : `src/bdd/resources/bdd/infrastructure/web/notes-de-version-dans-la-langue-choisie.feature`.
- **Autres preuves** : `NoteDeVersionTest` (champs facultatifs, longueurs, note entière en anglais),
  `RedigerLesNotesDeVersionTest`, `NotesDeVersionSurPostgresTest` (inscription et relecture), `NouveautesControllerTest`,
  Karma `nouveautes.spec.ts` et `notes-de-version.spec.ts`. Rien n'est traduit automatiquement.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Note rédigée entière en anglais | Lire en anglais | Titre et éléments anglais, langue `en` | Version anglaise servie |
| CE-02 | Note dont un élément n'a pas de version anglaise | Lire en anglais | Titre et éléments français, langue `fr` | Jamais de mélange; le français annoncé |
| CE-03 | Note rédigée entière en anglais | Lire en français | Titre et éléments français, langue `fr` | Le français reste servi en français |
