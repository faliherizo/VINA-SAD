# ADR-0023 — La réassignation d'une tâche s'inscrit à son historique; toute correction est motivée

- **Statut** : Proposé
- **Date** : 2026-11-18
- **Exigences** : Devis, Conformité fonctionnelle 2.7 (continuité des suivis, sans perte des tâches
  en cours), 4.6 (rectifications sans masquer l'original), 4.7 (correction associée à son auteur, sa
  date, son heure et, lorsque requis, son motif), 5.5 (réassignation avec traçabilité); DYN-05, DYN-08
- **Prolonge** : ADR-0011 (cycle de vie déclaratif), ADR-0018 (historique clinique en ajout seul)

## Contexte et problème

Deux gestes corrigeaient l'état du dossier sans dire pourquoi :

- **réassigner une tâche** remplaçait son porteur en place : ni journal d'utilisation, ni historique,
  ni motif. Une tâche passée de main en main pendant une absence ne disait plus qui l'avait portée;
- **rectifier une note d'intervention** ajoutait bien une note désignant l'originale (AD-24), mais sans
  motif : rien ne distinguait une faute de frappe d'un fait clinique révisé.

## Facteurs de décision

- Une suite de tâche doit se relire d'un trait (Devis 2.7), là où l'équipe la consulte déjà.
- Ajout seul imposé par la base (067, 062) : aucune ligne passée ne se réécrit.
- Mandat « tout dynamique » : ce qui dépend de l'organisation du service est un paramètre.
- Ne rien inventer pour le passé.

## Options envisagées

1. **Une ligne « réassignation » dans l'historique des tâches** (`tache_transition`), état inchangé,
   sans transition, avec l'intervenant d'avant et d'après (retenue).
2. Une table propre des réassignations, relue à côté de l'historique.
3. Le seul journal d'utilisation (acte `REASSIGNER_UNE_TACHE`).

## Décision

Option 1. La ligne part de l'état courant et y reste (`de = vers`, `transition` nulle,
`est_reassignation` vrai, `intervenant_avant` / `intervenant_apres`); la contrainte
`ck_tache_transition_nature` (Liquibase 070) remplace celle de 067 et admet exactement trois natures.
L'historique reste « complet » au sens de DYN-08 : une réassignation ne rompt pas la suite des états.
L'acte est **aussi** journalisé (`REASSIGNER_UNE_TACHE`) : l'historique sert l'équipe, le journal
l'audit. La réassignation exige la même portée d'équipe que la lecture de la tâche, et une tâche close
ne change plus de porteur.

Le motif de réassignation est exigé selon le paramètre d'établissement
`telesurveillance.tacheMotifDeReassignationExige` (booléen, **vrai par défaut**). La trace, elle, n'est
pas réglable.

La rectification d'une note exige un motif dans le domaine (`NoteIntervention.rectifier`), conservé en
`note_intervention.motif_rectification`; l'acte est journalisé sous `RECTIFIER_UNE_INTERVENTION`, et
non plus sous la consignation. Les rectifications antérieures restent sans motif et s'affichent
« Motif : non consigné (antérieur) »; la base n'exige donc pas le motif sur toute rectification, mais
refuse un motif sur une note qui ne rectifie rien.

Option 2 écartée : deux registres à recouper pour relire une tâche, et une seconde exception de
destruction à maintenir. Option 3 écartée : le journal consigne l'acte sans son texte ni ses porteurs,
et l'équipe ne le lit pas.

## Conséquences

- Positives : réassignation et rectification se relisent avec auteur, instant et motif; aucun nouveau
  déclencheur ni nouvelle exception de destruction (la table et ses exceptions de 067 suffisent).
- Négatives : `VueEtapeDeTache` porte une `nature` et deux porteurs que les autres lignes laissent
  vides; un établissement peut rendre le motif de réassignation facultatif.
- Suivi : la transition du cycle de vie (`transiter`) exige désormais la même portée d'équipe que la
  réassignation (2026-11-19, `GererLesTachesTest.transitionCloisonneeParLEquipe`).
- Hors portée : les réassignations passées ne sont pas reconstituées (ni auteur ni instant connus).
