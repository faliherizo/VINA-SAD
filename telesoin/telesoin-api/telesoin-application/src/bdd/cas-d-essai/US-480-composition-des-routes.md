# Cas d'essai — US-480 : professions et prestataires externes dans les routes

- **Exigence** : Devis 6.1 — routes par professions, catégories d'intervenants et prestataires autorisés (ADR-0119).
- **Objets essayés** : `CompositionDesRoutes` (domaine, route), `PlanifierLesRoutes` (application).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/planification/composition-des-routes.feature`.
- **Autres preuves** : `CompositionDesRoutesTest`, `RoutesApplicationTest` › composition.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Réglages éteints (défaut) | Composer | Une prestataire externe et une auxiliaire tiennent les soins infirmiers | Comportement d'avant inchangé |
| CE-02 | Soins infirmiers réservés aux infirmières; distinction des professions allumée | Composer | Seule l'infirmière les tient | 6.1 : profession |
| CE-03 | Prestataires externes écartés | Composer | La prestataire externe n'entre pas aux routes | 6.1 : prestataires autorisés |
