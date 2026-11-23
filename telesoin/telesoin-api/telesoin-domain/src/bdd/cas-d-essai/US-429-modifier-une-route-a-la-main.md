# Cas d'essai — US-429 : modifier une route à la main

- **Exigence** : Devis 6.2 — le répartiteur peut **modifier une route**, verrouiller des interventions et relancer
  l'optimisation.
- **Objets essayés** : `ModificationDeRoute.modifier` (domaine); `PlanifierLesRoutes.modifier` (application) —
  ADR-0073.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/route/modification-de-route.feature`.
- **Autres preuves** : `ModificationDeRouteTest`, `RoutesApplicationTest` › modification, `RoutesControllerTest`,
  Karma `routes.spec.ts`, e2e `routes.spec.ts` (au clavier, sans glisser-déposer).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Route de inf.a : visites A (fenêtre libre) puis B (dès 09:00) | Mettre B avant A | B à 09:00 (attente de sa fenêtre), A à 09:40 | 6.2 : l'ordre se modifie, les heures suivent |
| CE-02 | Visite C sur la route de inf.b | L'amener sur la route de inf.a | C quitte inf.b, entre chez inf.a | 6.2 : une visite change de route sans se perdre |
| CE-03 | Visite A sur la route de inf.a | Retirer A sans l'envoyer ailleurs | Refus : une visite ne quitte une route qu'en entrant dans une autre | 6.2 : rien ne se perd |
| CE-04 | Visite D dont la fenêtre finit à 08:20 | La placer en troisième | Refus : elle arriverait après sa fenêtre | 6.2 : la fenêtre reste respectée |
| CE-05 | Visite qui exige le permis de conduire | La confier à inf.b, sans le permis | Refus : compétences | 5.3 / 6.2 : les compétences restent exigées |
