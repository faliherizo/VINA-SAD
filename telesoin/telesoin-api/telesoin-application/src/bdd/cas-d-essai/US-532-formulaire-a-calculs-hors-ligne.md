# Cas d'essai — US-532 : formulaires à calculs, sections répétées, conditions et validations croisées remplis hors ligne

- **Exigence** : Devis 6.8 (documenter hors ligne l'information requise à l'intervention) — ADR-0140, suite d'ADR-0118
  et d'ADR-0129.
- **Objets essayés** : `VersionQuestionnaire.seRemplitHorsLigne` et `versionDuLangageExigee` (domaine),
  `FormulaireDeTournee.pourUnAppareil` (domaine), `TelechargerLaTournee`, `SynchroniserLesSaisies` et
  `RemplirUnFormulaire` (application), `ConcordanceDesCalculs` (domaine), branchés comme en production.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/tournee/formulaire-a-calculs-hors-ligne.feature`.
- **Doubles** : dépôts des questionnaires et des usagers en mémoire, journal des opérations en mémoire; calendrier de
  l'établissement à Montréal.
- **Autres preuves** : vecteurs de conformité `telesoin/langage-d-expressions/vecteurs-de-conformite.json` rejoués par
  `ExpressionsCasPartagesTest` (serveur), `expressions.spec.ts` (navigateur) et mobile `langage-d-expressions.test.ts`;
  `FormulaireHorsLigneTest`, `FormulaireDeTourneeTest`, `ConcordanceDesCalculsTest`, `EvaluateurDeterministeTest`
  (domaine); `AdaptateursDesFormulairesDeTerrainTest` (bootstrap); mobile `formulaires.test.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Formulaire « PLAIES » : section répétée, calcul, condition déclarative, validation croisée; formulaire « NOM » prérempli du dossier | Décider ce qui s'emporte | « PLAIES » se remplit hors ligne et exige le langage 1; « NOM » se remplit hors ligne aussi, sans langage (depuis US-538, ADR-0143) | 6.8 : le langage est évalué sur l'appareil; la valeur du dossier est emportée, datée, et comparée au rejeu (US-538) |
| CE-02 | « PLAIES » applicable à Jeanne | Un appareil annonçant le langage 1, puis un appareil qui n'en annonce aucun, téléchargent la tournée | Le premier reçoit ses questions, sections et validations; le second le reçoit nommé, non remplissable, langage exigé 1 | Un appareil trop ancien ne calcule pas autrement que le serveur : il refuse, et le dit |
| CE-03 | Rempli hors ligne : surfaces 12 et 4, profondeur « OUI » à la première ligne, détail, total calculé « 16 » | Synchroniser | « APPLIQUEE »; la fiche porte les lignes et le total recalculé « 16 » | Le serveur revalide et recalcule |
| CE-04 | Rempli hors ligne, total annoncé « 99 » | Synchroniser | « EN_CONFLIT », aucune fiche, une réconciliation ouverte | Un calcul divergent passe en conflit; rien n'est perdu |
| CE-05 | Rempli hors ligne : surfaces 25 et 10 (total 35, au-delà de 30) | Synchroniser | « EN_CONFLIT », aucune fiche | La validation croisée est revérifiée au serveur |
| CE-06 | Formulaire « AGE » (âge calculé à la date du jour); naissance 2000-03-01; saisi le 2027-02-28 à 23 h 30 à Montréal (04 h 30 UTC le 1er mars), âge annoncé « 26 » | Synchroniser | « APPLIQUEE »; la fiche porte l'âge « 26 » | `aujourdhui()` est le jour de la saisie au calendrier de l'établissement, non le jour UTC ni celui du rejeu |
