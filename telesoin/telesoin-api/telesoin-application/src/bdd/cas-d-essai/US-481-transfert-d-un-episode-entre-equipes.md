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

## Cas de bout en bout (interface web)

- **Essai** : `telesoin-ui/e2e/scenarios/transfert-de-suivi.spec.ts`; données : `telesoin-ui/e2e/donnees/transfert-de-suivi.json`.
- Chaque état est éprouvé par axe-core (SGQRI 008 3.0 / WCAG 2.2 AA), sans débordement, recouvrement ni texte
  recouvert, cibles d'au moins 24 px, aux quatre largeurs de référence (390, 768, 1280, 1680 px).

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| E2E-01 | Pilote clinique sur le dossier de télésuivi d'un usager | Ouvrir le dossier | Le formulaire « Transférer le suivi à une autre équipe » est présent, conforme et bien disposé |
| E2E-02 | Même situation | Valider sans équipe ni motif | Le message d'erreur dit quoi corriger; aucun appel au serveur; état conforme |
| E2E-03 | Même situation | Choisir une équipe, écrire le motif, valider | Une seule demande `POST /api/suivis/{usager}/equipe` portant l'équipe et le motif; succès annoncé |
| E2E-04 | Intervenant sans permission de réattribuer | Ouvrir le dossier | Aucun formulaire de transfert |
| E2E-05 | Même situation qu'E2E-01 | Remplir et valider au clavier seulement | Le transfert part; le focus reste visible |
