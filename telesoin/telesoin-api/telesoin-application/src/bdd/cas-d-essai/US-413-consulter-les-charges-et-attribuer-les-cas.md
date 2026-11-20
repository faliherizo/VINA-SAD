# Cas d'essai — US-413 : consulter les charges et attribuer les cas selon ses droits (application)

- **Exigences** : Devis 5.9 — charge de travail « d'une équipe et de chacun de ses intervenants selon une période
  définie, un territoire, le type d'activité »; 5.10 — « gestion des charges de cas selon le programme, le
  territoire et les paramètres disponibles dans la SOLUTION ».
- **Objets essayés** : `ConsulterLaChargeDeTravail.consulter`, `GererLesAttributionsDeCas` (attribuer,
  terminer, deLUsager), `ConsulterLaChargeDeCas.consulter` (ADR-0045), sur doubles en mémoire.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/charge/consulter-les-charges-et-attribuer.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Visite de 60 min de l'équipe SAD assignée à inf.a, rendue en 45 min | Le pilotage consulte la charge de travail de la semaine | inf.a : 60 planifiées, 45 réalisées | 5.9 : planifié contre réalisé par intervenant |
| CE-02 | Même visite, usager résidant à la Baie-des-Chaleurs | Filtrer sur le Rocher-Percé | Aucune minute | 5.9 : filtre par territoire |
| CE-03 | Pilotage limité à l'équipe de nuit | Consulter la charge de l'équipe SAD | Introuvable | Portée d'équipe (FONC-T01) |
| CE-04 | Intervenante sans permission | Consulter la charge de travail | Refus d'accès | Refus par défaut |
| CE-05 | Louise sans intervenant | Le pilotage l'attribue à inf.a comme pivot | Attribution active à l'historique; charge de inf.a : 1 usager sur une cible de 2 | 5.10 : attribution datée, comparée à la cible |
| CE-06 | Louise attribuée à inf.a comme pivot | L'attribuer à inf.b comme pivot | Refus « un titulaire » | 5.10 : rôle exclusif |
| CE-07 | Louise attribuée à inf.a | Le pilotage termine l'attribution, motif « Réorientation » | L'historique la garde, terminée; la charge de inf.a retombe à 0 | 5.10 : historique en ajout seul |
| CE-08 | Pilotage limité à l'équipe de nuit | Attribuer Louise à inf.a (équipe SAD) | Refus « membre d'une équipe » | Portée d'équipe |
