# Cas d'essai — US-538 : formulaire prérempli d'une donnée du dossier, rempli hors ligne

- **Exigence** : Devis 6.8 (documenter hors ligne l'information requise à l'intervention) — ADR-0143, suite d'ADR-0118,
  d'ADR-0129 et d'ADR-0140.
- **Objets essayés** : `VersionQuestionnaire.seRemplitHorsLigne` (domaine), `TelechargerLaTournee` (application),
  `SaisirUnFormulaire.preremplirLaTournee` (lecture journalisée des valeurs à emporter), `SynchroniserLesSaisies` et
  `RemplirUnFormulaire` (rejeu), `ConcordanceDuDossier` (domaine), branchés comme en production
  (`AdaptateursDesFormulairesDeTerrain`), sur la vraie source « fiche de l'usager » (`SourcesDeLaFicheUsager`).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/tournee/preremplissage-hors-ligne.feature`.
- **Doubles** : dépôts des questionnaires, des saisies et des usagers en mémoire; journal des opérations en mémoire;
  calendrier de l'établissement à Montréal; la réconciliation ouverte est comptée.
- **Autres preuves** : `ConcordanceDuDossierTest`, `PreremplissageDeTourneeTest`, `FormulaireHorsLigneTest` (domaine);
  `TourneeApplicationTest`, `SaisirUnFormulaireTest`, `RemplirUnFormulaireTest`, `SaisieRejouableTest`,
  `ReconciliationApplicationTest` (application); `AdaptateursDesFormulairesDeTerrainTest` et
  `LecturesJournaliseesArchitectureTest` (bootstrap); mobile `formulaires.test.ts` (préremplissage, mention datée,
  valeurs renvoyées au rejeu) et `coffre.test.ts` (paquet chiffré, effacé à l'échéance).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Formulaire « IDENTITE » : « NOM » prérempli du nom de la fiche, « TEL » du téléphone (Jeanne n'en a pas), « NOTE » sans source | Décider ce qui s'emporte | « IDENTITE » se remplit hors ligne, sans exiger de langage | 6.8 : le préremplissage ne garde plus le formulaire en ligne |
| CE-02 | Même formulaire, applicable à Jeanne | Un appareil télécharge la tournée | Le dossier de Jeanne emporte une seule valeur : « IDENTITE » / « NOM » = « Lavoie, Jeanne », lue à l'instant du téléchargement; rien pour « TEL » ni « NOTE », rien d'autre du dossier | Minimum nécessaire : les seules valeurs que les questions déclarent, datées |
| CE-03 | Valeur emportée « Lavoie, Jeanne », reprise telle quelle; le dossier n'a pas changé | Synchroniser | « APPLIQUEE »; la fiche porte « NOM » = « Lavoie, Jeanne » | Le serveur relit la valeur courante et la compare |
| CE-04 | Valeur emportée « Lavoie, Jeanne », reprise telle quelle; la fiche a été renommée « Lavoie-Roy, Jeanne » depuis | Synchroniser | « EN_CONFLIT », motif citant « Lavoie-Roy, Jeanne »; aucune fiche; une réconciliation ouverte | Un écart avec le dossier est signalé, la saisie n'est pas perdue (même mécanique que le reste) |
| CE-05 | Valeur emportée « Lavoie, Jeanne », remplacée par l'intervenante par « Lavoie-Roy, Jeanne »; la fiche a changé aussi | Synchroniser | « APPLIQUEE »; la fiche porte la réponse de l'intervenante | Une réponse modifiée est la sienne : pas d'écart à signaler |
