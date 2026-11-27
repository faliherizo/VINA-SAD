# Cas d'essai — US-539 : les plans antérieurs au tracé reçoivent le leur, par une reprise idempotente et journalisée

- **Exigences** : Devis 6.3 (afficher les routes sur une carte, avec la séquence, les distances et les temps) et 6.6
  (la route planifiée reste lisible telle qu'elle a été proposée) — ADR-0144 (après ADR-0062, ADR-0104, ADR-0125).
- **Objets essayés** : `ReconstituerLesTraces.reconstituer` (geste de l'exploitation, permission
  `planification.traces.reconstituer` qu'aucun rôle de départ ne contient) et `.pourLOrdonnanceur` (chaque
  établissement actif); `PlanifierLesRoutes.plan`, qui rend le tracé reconstitué et la date de sa reconstitution.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/planification/reprise-des-traces.feature`.
- **Doubles** : le moteur d'itinéraires à vol d'oiseau (`RoutesEnMemoire.Itineraires`, même contrat qu'OSRM),
  le dépôt des tracés reconstitués en mémoire (`RoutesEnMemoire.Traces`, fidèle au dépôt JDBC).
- **Autres preuves** : `RepriseDesTracesTest` (domaine), `RoutesApplicationTest` › reprise; `RoutesSurPostgresTest` ›
  reprise (Liquibase 196, ajout seul, cloisonnement); `RoutesSurBacASableTest` › reprise (OSRM en conteneur);
  `DestructionSurPostgresTest`; Karma `routes.spec.ts`; e2e `reprise-des-traces.spec.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Le plan de mardi a été établi avant le tracé des routes : la route de inf.a n'a pas de tracé | L'exploitation reprend les tracés manquants | Le bilan dit « terminée », un tracé reconstitué; le plan montre le tracé de inf.a, « reconstitué le » l'instant de la reprise; la version 1 est restée telle qu'elle a été planifiée | 6.3 : la carte suit les rues; 6.6 : seule la géométrie s'ajoute |
| CE-02 | CE-01 | L'exploitation reprend de nouveau les tracés manquants | Le bilan dit « terminée », aucun tracé reconstitué; le moteur n'a tracé qu'une route | Idempotence : une route consignée ne se reprend plus |
| CE-03 | Le plan de mardi sans tracé; aucun service d'itinéraires configuré | L'exploitation reprend les tracés manquants | Le bilan dit « service d'itinéraires absent », rien n'est consigné, le passage est journalisé | La reprise ne fait rien et le dit |
| CE-04 | Deux plans de mardi sans tracé | L'exploitation reprend les tracés par lots de 1, deux fois | Premier passage « à poursuivre », un tracé; le second reprend l'autre route | Lots bornés, reprise là où elle s'est arrêtée |
| CE-05 | Le plan de mardi sans tracé; le service d'itinéraires ne répond pas | L'exploitation reprend les tracés manquants, puis de nouveau une fois le service rétabli | Le premier passage dit « service en défaut », rien n'est consigné; le second reconstitue le tracé | Reprenable après interruption |
| CE-06 | Le plan de mardi sans tracé | Le pilotage, sans la permission de reprise, tente de reprendre les tracés | Refus; rien n'est consigné ni journalisé | Permission propre, refus par défaut |
