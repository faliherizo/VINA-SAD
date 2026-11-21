# Cas d'essai — US-411 (lot E5) : suivi des interventions (domaine)

- **Exigences** : Devis 5.6 — « permet de suivre les tâches planifiées, réalisées, partiellement réalisées,
  refusées, reportées, annulées et non assignées »; 3.5 — « met en évidence les consignes ou interventions
  requises pour une prestation sécuritaire ».
- **Objets essayés** : `InterventionSuivie.etat`, `SuiviDesInterventions` (decompte, deLIntervenant,
  dansLEtat), `EtatDeLIntervention.constate`, `ConsigneSignalee` (ADR-0051).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/servicerendu/suivi-des-interventions.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Occurrence prévue, assignée à inf.a, sans constat | Dériver l'état | Planifiée | 5.6 : ce qui est prévu et assigné est planifié |
| CE-02 | Occurrence prévue, sans participant, sans constat | Dériver l'état | Non assignée | 5.6 : « non assignée » = aucun participant |
| CE-03 | Occurrence prévue, assignée, constat « partiellement réalisé » | Dériver l'état | Partiellement réalisée | 5.6 : le constat du service rendu fait l'état |
| CE-04 | Occurrence annulée à la planification après un constat « refusé » | Dériver l'état | Refusée | 5.6 : ce qui a été constaté prime sur la planification |
| CE-05 | Occurrence annulée, sans constat | Dériver l'état | Annulée | 5.6 : l'annulation à la planification se suit |
| CE-06 | Occurrence suspendue avec les services de l'usager, sans participant | Dériver l'état | Suspendue | 5.6 : une suspension n'est pas un défaut d'assignation |
| CE-07 | Constat « reporté » | Dériver l'état | Reportée | 5.6 : chaque nature du critère 7.2 a son état |
| CE-08 | Cinq interventions : planifiée, non assignée, réalisée, refusée, annulée | Décompter | Un par état présent, zéro pour les autres, tous les états listés | 5.6 : décompte par état, zéro compris |
| CE-09 | Les mêmes, inf.b dans la réalisée et la refusée | Filtrer par inf.b | Deux interventions | 5.6 : filtre par intervenant |
| CE-10 | Les mêmes | Filtrer sur « non assignée » | Une intervention, sans participant | 5.6 : filtre par état dérivé |
| CE-11 | Consigne sans texte | La signaler | Refus : « catégorie et son texte » | 3.5 : une consigne signalée dit sa catégorie et son texte |
