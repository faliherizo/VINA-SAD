# Cas d'essai — US-421 (lot D2) : consignation par champ d'exercice, addenda, notes tardives, corrections motivées (domaine)

- **Exigences** :
  - Devis 4.1 — « La SOLUTION permet à chaque catégorie d'intervenants autorisés de documenter les
    observations, évaluations, interventions, notes et suivis relevant de son rôle et de son champ
    d'exercice. »
  - Devis 4.6 — « La SOLUTION permet les notes tardives, addendas et corrections sans masquer ni
    remplacer le contenu original. »
  - Devis 4.7 — « Toute correction d'une information clinique est associée à son auteur, sa date, son
    heure et, lorsque requis, son motif. »
- **Objet essayé** : `RegleDeConsignation`, `ChampsDExercice`, `MouvementDExercice`, `MotifDeCorrection`,
  `NoteIntervention.estTardive`, `NoteIntervention.completer`, `NoteIntervention.rectifier`,
  `CorrectionDeFiche.corriger` (ADR-0039).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/exercice/consignation-par-champ-d-exercice.feature`.

Les instants sont fixes : le domaine ne lit aucune horloge. Les champs d'exercice sont des valeurs du
référentiel « profession »; les essais les désignent par des identifiants opaques, jamais par un code.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Aucune règle définie pour un type de note | Un compte sans champ d'exercice consigne | Ouverte; motif de correction exigé | Défaut : aucune restriction nouvelle, motif exigé (lecture prudente de 4.7) |
| CE-02 | Règle : type réservé au champ « infirmière » | Un compte du champ « infirmière » consigne | Ouverte | Champ d'exercice autorisé |
| CE-03 | Même règle | Un compte du seul champ « travail social » consigne | Refus d'accès nommant le champ manquant | Le champ d'exercice est vérifié, refus par défaut |
| CE-04 | Même règle | Un compte sans aucun champ consigne | Refus d'accès | Aucun champ attribué n'ouvre une règle restreinte |
| CE-05 | Attribution « infirmière », attribution « travail social », retrait « infirmière » | Rejouer les mouvements | Champs : « travail social » seul | Registre en ajout seul, état calculé |
| CE-06 | Règle : motif exigé | Corriger avec un motif vide, puis avec « Erreur de saisie » | Refus, puis motif retenu, sans espaces superflus | Motif requis selon la règle (4.7) |
| CE-07 | Règle : motif facultatif | Corriger sans motif, puis avec un motif | Aucun motif, puis motif retenu | Règle configurable « motif requis » |
| CE-08 | Règle quelconque | Corriger avec un motif de 513 caractères | Refus | Motif borné à 512 caractères |
| CE-09 | Note réalisée à 08:00, seuil de 24 h | Consignée 3 h plus tard; 24 h pile plus tard; 26 h plus tard | Non tardive; non tardive; tardive (délai de 1560 min) | Note tardive au-delà du seuil |
| CE-10 | Note consignée 26 h après sa réalisation | La rectifier | La rectification n'est pas signalée tardive | Une correction n'est pas une note tardive |
| CE-11 | Note consignée | Ajouter un addenda | Addenda rattaché à la note, même usager et établissement, auteur et instant; la note reste inchangée et non rectifiée | Addenda distinct de la correction, l'original reste |
| CE-12 | Note consignée | Ajouter un addenda vide; ajouter un addenda daté d'avant la note | Deux refus | Un addenda dit quelque chose, et suit la note |
| CE-13 | Note consignée, règle à motif facultatif | La rectifier sans motif | Rectification sans motif, désignant l'originale | La règle, non le code, décide du motif |
| CE-14 | Fiche « GRILLE » remplie | La corriger par une nouvelle fiche du même formulaire et de la même version, avec motif | Correction liant l'originale et la corrective, motif, auteur et instant de la corrective | Correction de fiche par ajout (4.6) |
| CE-15 | Fiche remplie | La « corriger » par une fiche identique; par la fiche d'un autre formulaire; par une fiche d'une autre version | Trois refus | Une correction change quelque chose, sur le même formulaire, dans la même version |
