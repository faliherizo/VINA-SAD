# ADR-0043 — Services rendus : constat par occurrence, justification réglée, correction approuvée, rapprochement

- **Statut** : Proposé
- **Date** : 2026-11-20
- **Exigences** : Devis 7.1 (début, fin, durée, lieu, service, tâches), 7.2 (réalisé, partiellement réalisé,
  non réalisé, refusé, annulé, reporté, remplacé), 7.3 (justification selon des règles configurables), 7.4
  (autorisé, planifié, rendu et facturé comparés, écarts signalés), 7.5 (correction journalisée et soumise
  à approbation), 7.6 (plusieurs mécanismes de confirmation selon les profils), 9.1 (concordance facturé /
  autorisé / réalisé); achève 2.3 (première intervention)
- **Stories** : US-422, US-410 (lot G)
- **Prolonge** : ADR-0040 (planification), ADR-0029 (demandes), ADR-0030 (plans), ADR-0031 (journalisation),
  ADR-0023 et ADR-0039 (corrections motivées)

## Contexte et problème

La planification (lot E2) dit ce qui doit être fait; rien ne disait ce qui l'a été. La première
intervention d'une demande se déclarait à la main, et aucun écart entre l'autorisé, le planifié et le
rendu n'était signalé.

## Facteurs de décision

- Mandat « tout dynamique » : statuts, motifs et tâches sont des listes de l'établissement; seules les
  sept natures du critère 7.2, que le code lit, sont fixes.
- Ajout seul imposé par la base; corriger, c'est ajouter une version.
- Modules indépendants : le suivi ne lit aucune table de la planification, des demandes ni des plans.
- Ne rien inventer : aucun mécanisme de confirmation non demandé, aucune donnée de facturation.

## Options envisagées

1. **Statut du service sur l'occurrence planifiée** : simple, mais mêle prévu et rendu, et rend la
   correction destructive.
2. **Agrégat `ServiceRendu` par occurrence, versions en ajout seul** (retenue) : la première version est
   la confirmation, chaque suivante une correction qui ne vaut qu'approuvée par une autre personne.
3. **Cycle de vie configurable (DYN-08) pour le service rendu** : souple, mais la justification et les
   écarts dépendent de la nature, que le code doit lire; un cycle libre ne la garantit pas.

## Décision

Option 2.

- **Constat** (`ConstatDuService`) : statut (valeur du référentiel `statut-de-realisation`, dont l'attribut
  `nature` déclare l'une des sept natures), service rendu (celui du planifié par défaut), réalisation
  (période, durée au plus égale à la période, lieu, tâches du référentiel `tache-realisee`) si le service a
  eu lieu, justification (motif du référentiel `motif-de-non-realisation`, précision si le motif l'exige).
- **Justification** (7.3) : un paramètre booléen par nature dans le module `services-rendus`; par défaut,
  tout ce qui n'est pas entièrement réalisé se justifie.
- **Mécanismes** (7.6) : registre de stratégies, deux livrées — `PAR_L_INTERVENANT` (assigné à
  l'occurrence, permission de confirmer) et `SAISIE_ADMINISTRATIVE` (permission de saisir, portée
  d'équipe, provenance obligatoire); chacune s'active par un paramètre. La question 7.6 (signature de
  l'usager, géolocalisation, portail partenaire) reste ouverte : rien n'est inventé.
- **Correction** (7.5) : nouvelle version motivée, une seule en attente; approbation ou refus motivé par une
  autre personne qui a la permission d'approuver; chaque geste est journalisé.
- **Rapprochement** (7.4) : fonction pure du domaine; l'autorisé est lu par un port (une demande ni
  refusée ni annulée, un plan dont une version est en vigueur), le planifié par un autre; six écarts, dont
  l'écart de durée au-delà d'une tolérance paramétrable (15 minutes par défaut). File des écarts sur 31 jours
  au plus, dans la portée d'équipe.
- **Première intervention** (2.3) : un service rendu, même en partie, sur une intervention issue d'une
  demande la constate par un port; la demande décide (jalon posé une fois).
- **Persistance** : Liquibase 089, quatre tables en ajout seul (`services_rendus_en_ajout_seul`), effacées
  seulement par les destructions consignées.

## Conséquences

- 7.1, 7.2, 7.3, 7.5 démontrables; 7.6 démontrable pour deux mécanismes, la liste complète attend la
  réponse à la question 7.6; 7.4 démontrable pour autorisé / planifié / rendu.
- **Le facturé n'est pas rapproché** : la plateforme ne tient aucune donnée de facturation et le modèle des
  ententes avec les partenaires reste à définir; 9.1 reste partiel.
- Décisions à valider avec l'organisme : tolérance de 15 minutes; une demande « nouvelle » ou « fermée »
  autorise le service; un statut ajouté sans nature vaut « non réalisé »; motifs semés génériques.
- **Prolongé par l'ADR-0103 (2026-11-24)** : les trois autres candidats de la question 7.6 — signature de l'usager,
  géolocalisation, appel — sont des stratégies de plus au registre, désactivées par défaut, chacune avec sa preuve.
