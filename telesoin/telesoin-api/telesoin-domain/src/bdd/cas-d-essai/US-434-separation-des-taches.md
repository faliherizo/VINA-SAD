# Cas d'essai — US-434 : la séparation des tâches entre permissions, et la matrice des rôles

- **Exigence** : Devis 18.8 — attribuer les droits selon des rôles, groupes ou attributs, et pouvoir appliquer les
  principes de moindre privilège et de séparation des tâches.
- **Objets essayés** : `IncompatibiliteDePermissions`, `SeparationDesTaches`, `RolesDEtablissement`,
  `MatriceDesRoles` (domaine) — ADR-0082.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/identite/separation-des-taches.feature`.
- **Autres preuves** : `SeparationDesTachesTest`, `SeparationDesTachesApplicationTest`,
  `SeparationDesTachesControllerTest`, `IncompatibilitesDePermissionsSurPostgresTest`, `DestructionSurPostgresTest`,
  Karma `roles.spec.ts`, e2e `roles.spec.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Aucune règle déclarée | Composer un rôle qui propose et approuve les épurations | Accepté | La base livrée reste valide : aucune règle n'est semée |
| CE-02 | « proposer » et « approuver » déclarées incompatibles | Composer un rôle qui réunit les deux | Refus nommant les deux permissions | 18.8 : séparation des tâches à la composition |
| CE-03 | Même règle; l'intervenante propose par son rôle de départ | Lui attribuer un rôle qui approuve | Refus au nom du compte | 18.8 : le cumul des rôles d'une personne |
| CE-04 | Même règle; le rôle qui approuve est désactivé et attribué | Lui attribuer aussi un rôle qui propose | Refus | Un rôle désactivé compte : une réactivation le rendrait |
| CE-05 | Même règle | Déclarer la même paire, dans l'autre ordre | Refus | Une règle par paire |
| CE-06 | Un rôle réunit déjà les deux permissions | Déclarer la paire incompatible | Refus nommant le rôle | Une règle n'est pas violée dès sa déclaration |
| CE-07 | Même règle, un rôle qui approuve | Exporter la matrice | Une ligne par permission, « X » sous le rôle, l'incompatibilité citée | 18.8 : matrice des rôles et autorisations |
