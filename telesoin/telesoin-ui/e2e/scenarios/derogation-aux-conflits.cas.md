# Cas e2e — US-585 : dérogation tracée à un conflit d'assignation

- **Exigence** : Devis 5.3 et 5.5; réponses d'Urgences-santé (26-015-DO, addenda 7, Q4 et Q6) — une règle peut être
  levée par une personne autorisée, avec un motif, au journal. ADR-0184.
- **Écran** : `/agenda?occurrence=<rencontre>` (panneau « Occurrence choisie »), compte « pilote » (rôle de départ
  ROLE_TS_PILOTAGE, qui porte `planification.conflits.deroger`).
- **Données** : `e2e/donnees/derogation-aux-conflits.json`; la doublure `librairie/planification-simulee.ts` bloque
  la rencontre (« Permis de conduire valide » requis, non reconnu à inf.tremblay) et offre la dérogation au pilotage
  (`derogeable: true`), qu'elle n'accepte que demandée **et** motivée.
- **Contrôles à chaque état** : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement, aucun
  recouvrement, cibles ≥ 44 px, aux largeurs 390, 768, 1280 et 1680. L'état « bloqué, dérogeable » est aussi éprouvé
  par la liste des écrans (`ecrans-de-la-navigation.ts`, « Agenda — dérogation offerte »).

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-585-E1 | Pilote, panneau de la rencontre | « Assigner », cocher inf.tremblay, « Assigner » | alerte « Assignation bloquée par la règle de l'établissement : » et le conflit en clair; annonce « Assignation bloquée; vous pouvez y déroger en donnant un motif. »; champ « Motif de la dérogation » décrit par l'aide « … consignée sur l'assignation et au journal, à votre nom. »; bouton « Déroger et assigner »; aucun champ « Motif d'acceptation » |
| CE-585-E2 | CE-585-E1 | « Déroger et assigner » sans motif | alerte « Donnez le motif de la dérogation avant de déroger. »; rien n'est envoyé |
| CE-585-E3 | CE-585-E2 | motif « Seule infirmière de garde ce jour-là », « Déroger et assigner » | annonce « Intervenants assignés par dérogation : inf.tremblay. » (`role="status"`); le panneau dit « inf.tremblay assigné malgré : Bloquant — Compétence ou qualification manquante : Permis de conduire valide — motif : Seule infirmière de garde ce jour-là »; le formulaire est retiré |
