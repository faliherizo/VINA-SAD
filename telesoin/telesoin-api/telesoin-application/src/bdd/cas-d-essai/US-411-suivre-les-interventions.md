# Cas d'essai — US-411 (lot E5) : suivre les interventions d'une équipe (application)

- **Exigences** : Devis 5.6 — « permet de suivre les tâches planifiées, réalisées, partiellement réalisées,
  refusées, reportées, annulées et non assignées »; 3.5 — « met en évidence les consignes ou interventions
  requises pour une prestation sécuritaire ».
- **Objets essayés** : `SuivreLesInterventions` (ADR-0051), avec des doublures en mémoire des ports
  (interventions à suivre, occurrences prévues, consignes en vigueur) et la confirmation des services rendus.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/servicerendu/suivre-les-interventions.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Équipe SAD : visite de Louise réalisée par inf.a, visite refusée par inf.b, coordination sans participant, visite annulée; Louise a la consigne « Chien à attacher » | Le pilotage suit l'équipe | Quatre interventions, chacune avec son état en toutes lettres; décompte : 1 réalisée, 1 refusée, 1 non assignée, 1 annulée, 0 reportée | 5.6 : chaque état se suit et se compte |
| CE-02 | Même équipe | Le pilotage suit l'équipe | La visite réalisée de Louise signale « Risque au domicile : Chien à attacher » | 3.5 : les consignes en vigueur sont mises en évidence au suivi |
| CE-03 | Même équipe | Le pilotage filtre sur « Non assignée » | Une intervention, sans participant | 5.6 : filtre par état |
| CE-04 | Même équipe | Le pilotage filtre sur inf.b | Deux interventions : la refusée, l'annulée | 5.6 : filtre par intervenant |
| CE-05 | Même équipe | L'intervenante inf.a ouvre le suivi | Refus d'accès | Refus par défaut : le suivi est une vue de pilotage |
| CE-06 | Même équipe | Le pilotage demande 93 jours | Refus : « 92 jours au plus » | La période est bornée |
