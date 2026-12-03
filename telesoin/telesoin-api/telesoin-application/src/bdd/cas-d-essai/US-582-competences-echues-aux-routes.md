# Cas d'essai — US-582 (suite) : une compétence échue ne qualifie plus pour les routes

- **Exigence** : Devis 5.3 et 6.1 — les routes proposent des intervenants qui tiennent les compétences requises.
  Origine : réponses d'Urgences-santé (26-015-DO, addenda 8, M-04) — échue, la compétence ne qualifie plus.
- **Écart comblé** (2026-12-02, relevé à ADR-0185) : la composition des routes (`PlanifierLesRoutes`) lisait toutes
  les compétences reconnues, échues comprises; seule l'assignation les jugeait à leur date. Elle applique désormais
  la même règle : `valideJusquau` **inclus**, jugé au jour des occurrences routées.
- **Objet essayé** : `PlanifierLesRoutes.optimiser` (application), sur les doubles en mémoire.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/planification/competences-echues-aux-routes.feature`.
- **Autres preuves** : `RoutesApplicationTest` › compétences à échéance.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-582-R1 | Visite du mardi 2026-11-24 exigeant le permis; inf.a le tient jusqu'au 2026-11-24 | Tracer les routes du mardi | La visite est dans la route de inf.a | La date de validité est incluse |
| CE-582-R2 | Même visite; le permis de inf.a est échu le 2026-11-23 | Tracer les routes du mardi | La visite reste hors des routes : « aucun intervenant compétent » | Échue au jour de l'occurrence, elle ne qualifie plus |
| CE-582-R3 | Même visite; permis sans date de validité | Tracer les routes du mardi | La visite est dans la route de inf.a | Sans échéance, pas d'expiration |
