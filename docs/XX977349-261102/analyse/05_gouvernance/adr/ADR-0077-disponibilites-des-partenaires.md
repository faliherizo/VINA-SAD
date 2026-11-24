# ADR-0077 — Les disponibilités déclarées par les partenaires

- **Statut** : Proposé
- **Date** : 2026-11-23
- **Exigence** : Devis **8.4** (échanges bidirectionnels avec les partenaires autorisés)
- **S'appuie sur** : ADR-0047 (partenaires, portail, mandats)
- **Migration** : Liquibase 119

## Contexte et problème

Les échanges avec les partenaires passaient par leurs orientations, leurs mandats, les messages et les signalements
(ADR-0047), mais l'établissement ne savait pas si un partenaire pouvait prendre une nouvelle charge avant de lui
orienter une demande : les disponibilités n'étaient pas tenues.

## Décision

Le partenaire déclare depuis son portail une **disponibilité** : une période, le nombre de nouvelles prises en
charge qu'il peut accepter (zéro : aucune) et une précision. En ajout seul; la plus récente qui couvre un jour fait
foi pour ce jour (`D/partenaire/DisponibiliteDuPartenaire.enVigueurLe`). L'établissement lit celle du jour et celles à
venir dans la fiche du partenaire, au répertoire. `GET/POST /api/portail-partenaire/disponibilites`,
`GET /api/partenaires/{id}/disponibilites`.

## Options écartées

- Un calendrier de créneaux horaires : trop fin pour ce que l'établissement décide (orienter ou non une demande); à
  reprendre si l'organisme planifie les visites des partenaires dans la plateforme.
- Une capacité calculée par la plateforme à partir des mandats actifs : la capacité réelle du partenaire n'est connue
  que de lui.

## Conséquences

- Positives : avant d'orienter, l'établissement voit si le partenaire prend de nouvelles charges
  (`DisponibiliteDuPartenaireTest`, `PartenairesApplicationTest` › disponibilités,
  `DisponibilitesDesPartenairesSurPostgresTest`, BDD US-431, Karma, e2e `partenaires.spec.ts`).
- Négatives : la déclaration dépend de la diligence du partenaire; aucune relance n'est envoyée.
