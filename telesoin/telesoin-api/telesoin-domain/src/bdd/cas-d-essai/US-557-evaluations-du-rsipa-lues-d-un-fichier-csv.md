# Cas d'essai — US-557 : évaluations du RSIPA (ISO-SMAF, OEMC) lues d'un fichier CSV, avec leur provenance (domaine)

- **Exigence** : Devis 4.4 (« la SOLUTION préremplit les formulaires avec les données déjà disponibles au dossier afin
  d'éviter leur ressaisie, tout en indiquant leur provenance ») et 3.2 (fiche usager), précisés par l'addenda 1 —
  Q13 : « L'OEMC et le calcul des profils ISO-SMAF restent saisis dans le RSIPA. La solution doit **récupérer les
  informations pertinentes du RSIPA à partir d'un fichier CSV**, pour éviter la double saisie. »
- **Objet essayé** : `FormatDImportRsipa`, `LectureDuFichierRsipa`, `AppariementRsipa`, `RapportRsipa`,
  `ProfilIsoSmaf`, `ScoreSmaf` (ADR-0177).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/usager/evaluations-du-rsipa-lues-d-un-fichier-csv.feature`.
- **Données d'essai** : fictives. Le fichier suit le gabarit d'hypothèse (⛔ à confirmer sur un export réel du RSIPA) :
  `NAM;NO_USAGER_RSIPA;NOM;DATE_EVALUATION;PROFIL_ISO_SMAF;SCORE_SMAF;TYPE_EVALUATION;NO_EVALUATION;SOMMAIRE_OEMC`.
  Usagers de l'établissement : Louise Tremblay (NAM TREL48031201, identifiant RSIPA R-1001) et Marc Gagnon (NAM
  GAGM52061505, identifiant RSIPA R-1002). Jour de l'établissement : 2026-12-01.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Une ligne : NAM de Louise, R-1001, « Tremblay », 2026-11-03, profil 7, score -38,5 | Essayer le fichier | Ligne 2 **à verser** à Louise : profil 7, score -38,5, évaluée le 2026-11-03 | Appariement par identifiant fiable; rien n'est recalculé |
| CE-02 | La même ligne, déjà versée | Essayer de nouveau | Ligne 2 **déjà versée** | Ré-import sans effet (empreinte) |
| CE-03 | Une ligne au NAM de Louise et à l'identifiant R-1002 de Marc | Essayer | Ligne 2 **ambiguë** (identifiants discordants), candidats Louise et Marc | Rien n'est deviné |
| CE-04 | Une ligne au NAM de Louise, au nom « Gagnon » | Essayer | Ligne 2 **ambiguë** (nom discordant), candidate Louise | Le nom n'apparie jamais |
| CE-05 | Une ligne au seul nom « Tremblay », sans NAM ni identifiant | Essayer | Ligne 2 **rejetée** : identifiant absent | Jamais par le nom seul |
| CE-06 | Une ligne au profil 15 | Essayer | Ligne 2 **rejetée** : profil invalide | Profil ISO-SMAF de 1 à 14 |
| CE-07 | Une ligne au type « =HYPERLINK("x") » | Essayer | Ligne 2 **rejetée** : formule de tableur | Injection CSV neutralisée à l'entrée |
| CE-08 | Une ligne à verser, une ambiguë (CE-03) | Verser, la ligne ambiguë tranchée pour Marc | Deux évaluations versées : ligne 2 à Louise, ligne 3 à Marc | Décision humaine des ambiguïtés |
| CE-09 | Une ligne ambiguë (CE-03) | Verser en la tranchant pour un usager qui n'est pas candidat | **Refus** : « Pour la ligne 2, choisissez l'usager parmi ceux que ses identifiants désignent. » | La décision reste parmi les candidats |
| CE-10 | Un format dont l'en-tête attendu n'est pas celui du fichier | Essayer | **Refus** du fichier : « L'en-tête du fichier n'a pas les colonnes que le format nomme : … » | Format paramétrable, non deviné |
| CE-11 | — | Décrire un format sans colonne de NAM ni d'identifiant source | **Refus** : « Le format nomme la colonne du NAM ou celle de l'identifiant source : un usager ne s'apparie jamais par son nom. » | Identifiant fiable exigé |
