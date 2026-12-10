# ADR-0211 — Retrait d'une correspondance saisie par erreur

- **Statut** : Accepté
- **Date** : 2026-12-10
- **Exigence** : Devis **11.4** (dictionnaire des interventions et des services harmonisé avec les nomenclatures)
- **S'appuie sur** : ADR-0034 (rapports, vues et dictionnaire; correspondances datées qui se ferment sans s'effacer)
- **Story** : US-608 (restes relevés en campagne OVH)
- **Migration** : Liquibase 250 (`250-retrait-d-une-correspondance.sql`)

## Contexte et problème

Une correspondance du dictionnaire (un code I-CLSC ou local d'un service offert) vaut sur une période
« du premier jour inclus au dernier exclu », et se **ferme** : elle ne s'efface jamais, pour qu'un rapport d'il y a deux
ans dise sous quel code un service était transmis. Une nomenclature n'a qu'un code à la fois pour une valeur.

La campagne OVH (section 11.4) a montré l'impasse d'un code saisi par erreur le jour même : le fermer aujourd'hui
viderait sa période (refusée par le domaine et par la contrainte `ck_dictionnaire_correspondance_validite`), et le bon
code est refusé parce qu'il chevauche l'erroné. L'administration devait attendre le lendemain. Une correspondance à
venir (premier jour futur) était dans la même impasse : rien ne permettait de l'annuler avant qu'elle commence.

## Options considérées

1. **Effacer la correspondance** tant qu'elle n'a pas valu un jour passé.
2. **Admettre une période vide** (`au = du`) comme marque d'annulation.
3. **Un retrait distinct de la période** : qui et quand, la période inchangée.
4. **Corriger le code en place** tant que la correspondance n'a pas valu un jour passé.

## Décision

Option 3. `Correspondance` gagne un `Retrait` facultatif (`par`, `a`). Une correspondance retirée :

- ne couvre aucun jour (`couvre`, donc `enVigueurLe`) et ne chevauche rien — le bon code s'ajoute aussitôt;
- reste lisible à la fiche, marquée « retirée, saisie par erreur », avec qui l'a retirée et quand;
- ne sort plus au CSV du dictionnaire, puisqu'elle n'a valu aucun jour;
- ne se ferme ni ne se retire une seconde fois.

Seule se retire une correspondance dont le premier jour est **aujourd'hui ou plus tard** (calendrier de
l'établissement). Celle qui a valu un jour passé a pu être transmise sous ce code : elle se ferme, comme avant. Le geste
est réservé à l'administration du dictionnaire (`referentiel.dictionnaire.administrer`) et journalisé
(`ADMINISTRER_LE_DICTIONNAIRE_DES_INTERVENTIONS`). Point d'entrée :
`POST /api/dictionnaire-des-interventions/{type}/{valeur}/correspondances/{correspondance}/retrait` (204).

## Conséquences

- **Positives** : la correction se fait le jour même; rien ne s'efface (`AucuneSuppressionPhysiqueArchitectureTest`
  inchangé); la période et sa contrainte en base ne changent pas de sens; l'historique dit qui a retiré quoi.
- **Négatives** : deux colonnes facultatives (`retiree_par`, `retiree_a`, contrainte « les deux ou aucune »); un code
  retiré le jour même a pu être lu par une extraction faite plus tôt dans la journée — l'extraction suivante ne le
  porte plus, et le journal dit l'heure du retrait.
- **Options écartées** : (1) contredit l'invariant « rien ne s'efface » et perdrait la trace de l'erreur;
  (2) donnerait à une période vide deux sens (fermée le jour même, ou annulée) et obligerait à changer la contrainte et
  chaque lecteur de période; (4) réécrirait une correspondance déjà lue, contraire à ADR-0034.
