# ADR-0076 — Relier une consultation consignée à l'occurrence planifiée qu'elle réalise

- **Statut** : Proposé
- **Date** : 2026-11-23
- **Exigence** : Devis **5.8** (planifier et suivre, dans un même agenda, visites, appels, téléconsultations…)
- **S'appuie sur** : ADR-0074 (appels reliés aux occurrences), ADR-0043 (services rendus)
- **Migration** : Liquibase 118

## Contexte et problème

Les appels tenus dans la plateforme se reliaient à l'occurrence qu'ils réalisent (ADR-0074); les consultations
consignées au dossier de santé, non : une téléconsultation planifiée se confirmait sans lien avec la consultation
qui en garde le constat.

## Décision

Même modèle que les appels. Port `D/servicerendu/ConsultationsTenues`, dont l'adaptateur `ConsultationsTenuesDuDossier`
lit les consultations du dossier qui **font foi** (closes; une consultation rectifiée cède la place à sa
rectification) réalisées le jour de l'occurrence; `LienDeConsultation` (même usager, même jour), en ajout seul
(`lien_consultation_occurrence`); `RelierLesConsultations`; `GET/POST /api/services-rendus/occurrences/{id}/consultations`;
encart « Consultations consignées ce jour-là » sur l'écran du service rendu.

## Options écartées

- Exiger l'occurrence à la consignation de la consultation : alourdit la consignation et ne vaut pas pour une
  consultation non planifiée.
- Relier une consultation encore ouverte : son constat peut encore changer; seule une consultation close fait foi.

## Conséquences

- Positives : planifié et réalisé se suivent jusqu'au dossier de santé (`ConsultationsDesOccurrencesTest`,
  `ServicesRendusApplicationTest` › consultations, `LiensDeConsultationSurPostgresTest`, BDD US-430 CE-05 et CE-06,
  Karma, e2e `services-rendus.spec.ts`).
- Négatives : le rattachement se fait au jour; deux occurrences du même usager le même jour proposent les mêmes
  consultations.
