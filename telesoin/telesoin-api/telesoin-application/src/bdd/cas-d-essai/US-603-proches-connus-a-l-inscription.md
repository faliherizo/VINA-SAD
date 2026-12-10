# Cas d'essai — US-603 : les proches déjà connus proposés à l'inscription d'une personne-ressource

- **Exigence** : demande du 2026-12-08 — choisir une personne existante dès trois caractères plutôt que la ressaisir.
  Devis 3.2 (fiche et personnes-ressources).
- **Objet essayé** : `ProchesConnus` (cas d'utilisation), port `DepotComptes`.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/usager/proches-connus.feature`.
- **Autres preuves** : `ProchesConnusTest`, `ParcoursHttpCompletTest` (`GET /api/registre-usagers/proches-connus`),
  Karma `fiche-usager.spec.ts`, e2e `fiche-usager.spec.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Les comptes « Lise Gagnon » (proche), « Émilie Gagnon » (intervenante), « Jean Gagné » (usager) | Une personne de l'inscription saisit « gag » | Seule « Lise Gagnon » est proposée | Seuls les comptes de proche sont proposés |
| CE-02 | Le compte de proche « Paul Gagnon », désactivé | Saisie « paul » | Rien n'est proposé | Un compte désactivé ne se propose pas |
| CE-03 | Le compte de proche « Émile Bélanger » | Saisie « BELAN » | « Émile Bélanger » est proposé | Accents et casse ignorés |
| CE-04 | Les mêmes comptes | Saisie « ga » | Rien n'est proposé | Trois caractères au moins |
| CE-05 | Les mêmes comptes | Un proche saisit « gag » | Refus : accès refusé | Seul qui modifie les fiches parcourt les proches |

La source est l'annuaire des comptes, jamais les personnes-ressources des autres fiches. Les proposer dirait de qui
tel proche s'occupe ailleurs.
