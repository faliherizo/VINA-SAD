# ADR-0019 — Fuseau des rappels : celui de l'établissement, surcharge explicite facultative

- **Statut** : Proposé
- **Date** : 2026-11-18
- **Exigences** : DYN-05 (fuseau de l'établissement), section 10.3 de l'avis (horaire des rappels)
- **Stories** : US-205

## Contexte et problème

DYN-05 a fait du fuseau horaire un paramètre de l'établissement (`plateforme.fuseauHoraire`, lu par
`CalendrierDesEtablissements`). Le réglage des rappels portait déjà son propre fuseau
(`reglage_rappels.fuseau`, Liquibase 029), obligatoire, et son défaut `ReglageDesRappels.parDefaut`
fixait `America/Toronto` pour tous. Deux sources pour la même information : un établissement de
Vancouver qui n'avait jamais réglé ses rappels les recevait à 5 h 30, heure du Pacifique (8 h 30 à
l'Est), et changer le fuseau de l'établissement ne changeait rien aux rappels.

## Facteurs de décision

- Une seule source par défaut pour « l'heure de l'établissement » (DYN-05).
- Aucune perte de données, aucun changement d'horaire pour un établissement qui a enregistré le sien.
- Un besoin légitime de surcharge demeure : l'extrême est de la Côte-Nord (Blanc-Sablon, heure de
  l'Atlantique) peut relever d'un établissement réglé sur l'heure de l'Est.

## Options envisagées

1. **Défaut au fuseau de l'établissement; le fuseau des rappels devient une surcharge facultative**
   (retenue).
2. Supprimer le fuseau des rappels et migrer les valeurs vers le paramètre de l'établissement.
3. Garder le fuseau obligatoire des rappels, en changeant seulement le défaut.

## Décision

Option 1.

- `ReglageDesRappels` porte le fuseau **effectif** (`fuseau`) et dit s'il est **imposé**
  (`fuseauImpose`). `parDefaut(etablissement, fuseauDeLEtablissement)` n'impose rien.
- Liquibase 064 rend `reglage_rappels.fuseau` facultatif : `NULL` = celui de l'établissement, relu à
  chaque lecture (l'adaptateur JPA reçoit `CalendrierDesEtablissements`). Aucune ligne n'est
  réécrite : les fuseaux déjà enregistrés restent des surcharges explicites.
- `HoraireDesRappels` (application) rend le réglage en vigueur : celui de l'établissement, ou le
  défaut au fuseau de l'établissement — partagé par l'écran, l'envoi automatisé et le réglage.
- API : `PUT /api/communication/reglage-des-rappels` accepte un `fuseau` vide ou absent (= celui de
  l'établissement); la vue rend `fuseauImpose`. L'écran offre « Celui de l'établissement » en premier
  choix, et conserve dans la liste un fuseau imposé qui n'y figurerait pas, pour qu'un
  réenregistrement ne le retire pas en silence.

## Conséquences

- Positives : un établissement qui n'a rien réglé suit son propre fuseau; changer le fuseau de
  l'établissement s'applique aux rappels qui le suivent, sans réenregistrement.
- Négatives : les établissements qui avaient enregistré un horaire gardent leur fuseau imposé, même
  s'ils l'avaient laissé à la valeur proposée par l'ancien formulaire (America/Toronto) sans le
  vouloir. Il faut le choisir « Celui de l'établissement » pour suivre DYN-05; on ne peut pas
  distinguer, a posteriori, un choix délibéré d'une valeur par défaut acceptée.
- Option 2 écartée : elle déciderait à la place de l'établissement que le fuseau de ses rappels
  vaut pour toutes ses dates d'effet, et écraserait un paramètre éventuellement réglé autrement.
- Option 3 écartée : la double source subsisterait pour tout réglage enregistré.
