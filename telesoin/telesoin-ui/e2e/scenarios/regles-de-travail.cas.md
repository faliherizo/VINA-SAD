# Cas e2e — US-583 : règles de travail paramétrables, écart signalé à l'assignation

- **Exigence** : Devis 5.1 et 5.3; réponses d'Urgences-santé (26-015-DO, addenda 7, Q8 et Q15; addenda 4,
  convention). ADR-0185.
- **Écran** : `/agenda?occurrence=<visite>` (panneau « Occurrence choisie »), compte « pilote ».
- **Données** : `e2e/donnees/regles-de-travail.json`. Le scénario sert la réponse du serveur à l'assignation (le
  calcul des règles est éprouvé par le domaine, l'application et l'essai sur PostgreSQL) : un premier envoi lève
  l'avertissement `REGLE_DE_TRAVAIL` (409) qui dit la règle et de combien; avec un motif, il est accepté (200); le
  serveur réglé pour bloquer (422, `derogeable`) l'offre à la dérogation.
- **Contrôles à chaque état** : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement, aucun
  recouvrement, cibles ≥ 44 px, aux largeurs 390, 768, 1280 et 1680.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-583-E1 | Pilote, panneau de la visite du mardi 24 | « Assigner » inf.gagnon | alerte « Avertissements : acceptez-les en donnant un motif. » suivie de « inf.gagnon — Avertissement — Règle de travail franchie (9 h 30 prévues le 2026-11-24, maximum 8 h par jour : dépassement de 1 h 30) »; champ « Motif d'acceptation » |
| CE-583-E2 | CE-583-E1 | motif « Remplacement d'une collègue absente », « Accepter et assigner » | « Intervenants assignés : inf.gagnon. » annoncé; le motif et l'écart sont partis au serveur |
| CE-583-E3 | Établissement réglé pour bloquer la règle de travail | « Assigner » inf.gagnon | « Assignation bloquée par la règle de l'établissement : » et le même écart; « Motif de la dérogation » et « Déroger et assigner » offerts |
