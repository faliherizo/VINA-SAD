# ADR-0018 — Historique clinique en ajout seul, imposé par le dépôt et par la base

- **Statut** : Proposé
- **Date** : 2026-11-18
- **Exigences** : FONC-T02 (Contrat 10.12), FONC-S06, FONC-S07 (Contrat 10.23.06)
- **Stories** : US-301

## Contexte et problème

Les transitions d'alerte (`alerte_transition`), les transitions d'épisode de suivi
(`episode_suivi_transition`) et les éléments produits par une synthèse d'aide à l'interprétation
(`synthese_observation`, `synthese_piste`, `synthese_piste_element`, `synthese_recommandation`) sont un
historique : le domaine n'en retire ni n'en réordonne aucun. Leurs collections JPA étaient pourtant
déclarées `cascade = ALL, orphanRemoval = true`, et le dépôt fusionnait une entité reconstruite à
chaque enregistrement : Hibernate effaçait toute la collection puis la réinsérait, contenu conservé,
identifiants renouvelés. L'historique restait lisible, mais n'était plus celui qu'on avait écrit, et
rien n'empêchait qu'il ne le soit plus du tout. `AucuneSuppressionPhysiqueArchitectureTest` signalait
l'écart comme connu.

## Facteurs de décision

- Historique non destructif (FONC-T02) : une ligne écrite n'est ni modifiée ni effacée.
- Preuve opposable : la règle tient même pour qui écrit en SQL, pas seulement pour le code.
- Destruction sur instruction (10.23.06) : ces lignes sont des renseignements de l'usager; elles
  doivent disparaître avec lui (portée USAGER) et avec l'établissement (fin de contrat).
- Comportement observable inchangé : mêmes vues, même ordre.

## Options envisagées

1. **Écriture des seules lignes nouvelles par le dépôt, collections en lecture seule, déclencheur
   « ajout seul » en base, levé par une destruction sur instruction en cours** (retenue).
2. Séparer l'état courant de l'agrégat de son historique en deux agrégats distincts (journal
   d'événements de l'alerte, projection d'état).
3. Garder la cascade sans `orphanRemoval`.

## Décision

Option 1.

- Les collections d'historique sont `@OneToMany(mappedBy = …)` sans cascade, les entités filles
  `@Immutable`. Le dépôt charge l'entité existante, y recopie l'état courant, puis n'insère que les
  éléments qui suivent ceux déjà en base (`HistoriqueEnAjoutSeul.aAjouter`), par un port
  `Repositories.AjoutSeul` qui n'offre que `save`. Un historique plus court que la base est refusé.
- Liquibase 062 pose sur les six tables un déclencheur `historique_clinique_en_ajout_seul()` qui
  refuse `update`, `delete` et `truncate` (« ajout seul », « immuable »), sauf la suppression par :
  - une destruction de fin de contrat en cours (`destruction_de_fin_de_contrat_en_cours`, 051), aux
    mêmes conditions que le journal;
  - une destruction d'usager sur instruction en cours (`destruction_d_usager_en_cours`, nouvelle) :
    instruction de portée USAGER consignée, non exécutée, pour l'établissement et l'usager mêmes de
    la ligne, lus sur le parent.
- `EffaceurDeDonneesJdbc` annonce désormais toute instruction (`telesoin.destruction_en_cours`), et
  non plus seulement celle de fin de contrat : la base décide de ce que l'annonce ouvre. Les verrous
  du journal, du registre de sécurité et des versions publiées ne cèdent toujours qu'à la fin de
  contrat (leurs fonctions exigent la portée ETABLISSEMENT).

Option 2 écartée : refonte des agrégats `Alerte` et `EpisodeSuivi` et de leurs lectures, pour un gain
nul sur l'exigence — l'état courant reste mutable dans les deux cas. Option 3 écartée : la fusion
d'une collection reconstruite insère des doublons au lieu d'effacer.

## Conséquences

**Positives** : historique identique, ligne pour ligne, d'un enregistrement à l'autre (identifiants,
horodatages, version de ligne); règle vérifiée par la base; plus aucune collection clinique dans la
liste blanche `orphanRemoval`.
**Négatives** : une lecture de l'entité avant chaque enregistrement (la fusion la faisait déjà);
l'ordre de relecture des transitions reste l'horodatage, comme avant — deux transitions au même
instant n'ont pas d'ordre garanti. Aucune donnée existante n'est déplacée ni réécrite.

## Conformité

- `HistoriqueCliniqueSurPostgresTest` : réenregistrer n'altère aucune ligne (identifiant, horodatage,
  `xmin`); la base refuse toute modification, suppression et troncature; une instruction d'usager
  n'ouvre que ses lignes, jamais celles d'un autre ni le journal.
- `DestructionSurPostgresTest` : les destructions d'usager et de fin de contrat effacent ces tables;
  `tablesProtegeesConnues` les connaît.
- `AucuneSuppressionPhysiqueArchitectureTest` : liste blanche `orphanRemoval` réduite aux brouillons et
  définitions non cliniques.

## Liens

ADR-0013 (journal inaltérable) · ADR-0015 (destruction) · Liquibase 051, 062 · FONC-T02.
