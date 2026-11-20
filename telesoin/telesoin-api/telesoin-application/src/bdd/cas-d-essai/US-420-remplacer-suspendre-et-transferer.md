# Cas d'essai — US-420 : remplacer, suspendre et transférer selon ses droits (application)

- **Exigence** : Devis 2.7 (continuité lors d'une absence, d'un remplacement, d'un transfert de charge),
  5.5 (réassigner une intervention ou un rendez-vous avec traçabilité), 5.11 (suspendre et reprendre les
  services, avec motif, dates et interventions touchées), 5.12 (transfert en bloc sans perte).
- **Objet essayé** : `RemplacerUnIntervenant`, `SuspendreLesServices`, `TransfererLaCharge` (ADR-0044), sur
  les doubles en mémoire et la disponibilité calculée par le lot E1.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/planification/remplacer-suspendre-et-transferer.feature`.
- **Situation de départ commune** : aujourd'hui lundi 23 novembre 2026, 10 h à Toronto; l'équipe SAD
  compte inf.a (semaine, 8 h à 16 h), inf.b (aucun horaire) et le pilote; Louise Tremblay est inscrite;
  une visite à domicile chez elle mardi à 9 h est assignée à inf.a.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | inf.a absente mardi | Le pilotage demande les remplaçants de la visite | inf.b proposée, avec l'avertissement INDISPONIBILITE | Proposition passée aux contrôles (2.7, 5.3) |
| CE-02 | — | Remplacement d'inf.a par inf.b sans motif d'acceptation | Attend un motif pour INDISPONIBILITE | Avertissement à accepter |
| CE-03 | — | Remplacement avec motif d'acceptation, motif « absence » | inf.b participe; le remplacement nomme inf.a, le motif et l'auteur | Réassignation tracée (5.5) |
| CE-04 | — | Une intervenante tente le remplacement | Refus faute de droit | Refus par défaut |
| CE-05 | — | Le pilotage suspend les services de Louise (hospitalisation) dès mardi | La visite est suspendue et listée dans la suspension | Interventions touchées (5.11) |
| CE-06 | Services suspendus dès mardi | Reprise le mardi | La visite est de nouveau prévue | Reprise (5.11) |
| CE-07 | — | Aperçu du transfert en bloc d'inf.a à inf.b dès mardi | La visite figure, transférable; rien n'est écrit | Aperçu avant exécution (5.12) |
| CE-08 | — | Transfert en bloc exécuté avec motif d'acceptation | Rapport : 1 élément transféré; la visite est portée par inf.b | Transfert sans perte (2.7, 5.12) |
