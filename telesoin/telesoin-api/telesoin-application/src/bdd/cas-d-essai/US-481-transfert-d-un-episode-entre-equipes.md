# Cas d'essai — US-481 : transférer un épisode de suivi à une autre équipe

- **Exigence** : FONC-P10 (fin d'épisode, transfert) — `09_tracabilite_exigences_fonctionnelles.md` (ADR-0119).
- **Objets essayés** : `ConfierLesSuivis.transferer` (application, suivi); point d'entrée
  `POST /api/suivis/{usager}/equipe`; écran « Gestion du suivi » › `ts-transfert-de-suivi`.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/suivi/transfert-d-un-episode.feature`.
- **Autres preuves** : `ConfierLesSuivisTest` › transfertEntreEquipes, `TransfertDesSuivisControllerTest`, Karma
  `transfert-de-suivi.spec.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Épisode tenu par l'équipe Est | La coordonnatrice le transfère à l'équipe Ouest, motivé | L'équipe Ouest le tient; le motif est à l'historique | Transfert entre équipes |
| CE-02 | Même situation | Transférer sans motif | Refusé, rien ne change | Motif exigé |
| CE-03 | Même situation | Transférer à une équipe dissoute | Refusé | Équipe active seulement |
