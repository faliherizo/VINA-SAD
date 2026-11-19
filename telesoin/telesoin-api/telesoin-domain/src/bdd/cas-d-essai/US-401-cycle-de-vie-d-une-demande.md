# Cas d'essai — US-401 : cycle de vie d'une demande de services (domaine)

- **Exigence** : Devis 2.2 — « prioriser, assigner, réassigner, suspendre, refuser, fermer et rouvrir une
  demande avec motif et traçabilité ».
- **Objet essayé** : `DemandeDeService.transiter`, sur le cycle par défaut `CycleDeVieDesDemandes` (ADR-0029).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/demande/cycle-de-vie-d-une-demande.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Une demande vient d'être reçue | — | État « RECUE », nature NOUVELLE, un événement de réception à l'historique | Toute demande entre par l'état initial du cycle retenu |
| CE-02 | Demande reçue | « PRENDRE_EN_CHARGE » sans motif | État « EN_TRAITEMENT », nature EN_COURS | Une transition sans motif exigé passe sans motif |
| CE-03 | Demande prise en charge | « FERMER » sans motif | Refus « exige un motif »; l'état reste « EN_TRAITEMENT » | Fermer exige un motif, et un refus ne change rien |
| CE-04 | Demande prise en charge | « FERMER » avec motif, puis « ROUVRIR » avec motif | État « EN_TRAITEMENT », nature EN_COURS | Une demande fermée se rouvre, motif à l'appui |
| CE-05 | Demande fermée | « ROUVRIR » sans motif | Refus « exige un motif »; l'état reste « FERMEE » | Rouvrir exige un motif |
| CE-06 | Demande reçue | « ANNULER » avec motif, puis « PRENDRE_EN_CHARGE » | Refus « n'est pas possible »; l'état reste « ANNULEE » | L'annulation clôt le cycle : aucune transition n'en part |
| CE-07 | Demande reçue | « FERMER » avec motif | Refus « n'est pas possible depuis « Reçue » » | Seules les transitions offertes depuis l'état courant existent |
