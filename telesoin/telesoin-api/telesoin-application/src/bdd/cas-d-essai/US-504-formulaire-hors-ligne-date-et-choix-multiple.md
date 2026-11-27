# Cas d'essai — US-504 : dates et choix multiples remplis hors ligne pendant la visite

- **Exigence** : Devis 6.8 (documenter hors ligne l'information requise à l'intervention) — ADR-0129, suite d'ADR-0118.
- **Objets essayés** : `VersionQuestionnaire.seRemplitHorsLigne` (domaine), `SynchroniserLesSaisies` et
  `RemplirUnFormulaire` (application), branchés comme en production par un adaptateur de `FormulairesDeTerrain`.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/tournee/formulaire-hors-ligne-date-et-choix-multiple.feature`.
- **Doubles** : dépôts des questionnaires et des usagers en mémoire, journal des opérations en mémoire.
- **Autres preuves** : `FormulaireHorsLigneTest` (domaine), `AdaptateursDesFormulairesDeTerrainTest` (bootstrap),
  mobile `npm test` › `formulaires.test.ts` (rendu, saisie, contrôle local de la date et des codes).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Un formulaire « Visite à domicile » à date et choix multiple; un formulaire « IMC » à valeur calculée | Décider ce qui s'emporte | Les deux se remplissent hors ligne (le second depuis ADR-0140, US-532 : l'appareil évalue le langage d'expressions) | 6.8 : dates et choix multiples hors ligne; calculs hors ligne depuis ADR-0140 |
| CE-02 | Rempli hors ligne : date « 2027-02-28 », aides « CANNE,MARCHETTE » | Synchroniser | Saisie « APPLIQUEE »; la fiche porte les deux réponses telles quelles | Le serveur revalide et verse |
| CE-03 | Rempli hors ligne : date « 2027-02-30 » (jour inexistant) | Synchroniser | Saisie « EN_CONFLIT », aucune fiche, une tâche de réconciliation | Validation au serveur : une date illisible ne passe pas |
| CE-04 | Rempli hors ligne : aides « CANNE,FAUTEUIL » (code non offert) | Synchroniser | Saisie « EN_CONFLIT », aucune fiche | Validation au serveur : un code de choix inconnu ne passe pas |
