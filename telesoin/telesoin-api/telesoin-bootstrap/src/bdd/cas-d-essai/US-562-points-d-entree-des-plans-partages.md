# Cas d'essai — US-562 : points d'entrée des partenaires nommés au plan et du plan lu au portail (de bout en bout, PostgreSQL réel)

- **Exigence** : Devis 4.2 et 8.2, précisés par l'addenda 1 — Q18 : le PSI peut inclure des partenaires externes,
  documentés au plan et, au besoin, dotés d'un accès sécurisé en lecture seule, limité selon leur rôle et les règles
  de l'établissement. Sécurité : refus par défaut, aucune écriture au portail, rien d'autre du dossier, cloisonnement
  des établissements et des partenaires (8.3, FONC-T01), lectures journalisées (16.13).
- **Objet essayé** : `GET|POST /api/partenaires-des-plans/usagers/{usager}/plans/{plan}`,
  `POST …/nominations/{nomination}/retrait`, `POST …/nominations/{nomination}/acces`, `POST …/acces/{acces}/retrait`,
  `GET /api/portail-partenaire/plans`, `GET /api/portail-partenaire/plans/{acces}` (`PartenairesDesPlansController`),
  ADR-0178, dans l'application démarrée sur PostgreSQL (Testcontainers).
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/partenaire/points-d-entree-des-plans-partages.feature`.
- **Prérequis** : un démon Docker (comme les autres essais `*SurPostgresTest`).
- **Situation de départ commune** : un établissement neuf, tous modules actifs; les règles du type EÉSAD ouvrent les
  plans partagés et montrent le plan complet; l'« EÉSAD de la Côte » (Julie rattachée) et l'« Autre EÉSAD » (Paul
  rattaché) au répertoire; le PSI de Louise en vigueur, dont « Hygiène assurée » est confié à l'EÉSAD de la Côte et
  « Repas livrés » à la Popote roulante; un PI de Louise.

| Cas | Situation de départ | Requête | Réponse attendue | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | — | `GET …/plans/{psi}` par l'intervenante; puis par Julie | 200, l'EÉSAD parmi les partenaires à nommer; puis 403 | Lecture sous les droits des plans; le partenaire n'y entre pas |
| CE-02 | — | `POST …/plans/{psi}` (nommer l'EÉSAD, rôle « Aide à l'hygiène ») par l'intervenante; par le pilotage; corps mal formé | 201 avec le rôle; 403; 400 | Rédaction du plan exigée |
| CE-03 | — | `POST …/plans/{pi}` | 422, « n'engage pas de partenaire hors de l'établissement » | Seul un type intersectoriel nomme des partenaires (attribut du type) |
| CE-04 | L'EÉSAD nommée | `POST …/nominations/{nomination}/acces`, fin dans un mois; puis fin dans deux ans | 201, « EN_VIGUEUR »; 422 | Accès borné par une date de fin |
| CE-05 | Accès ouvert, portée « éléments qui le concernent » | `GET /api/portail-partenaire/plans` puis `GET …/plans/{acces}` par Julie | 200, le PSI; 200, « Hygiène assurée » sans « Repas livrés » | Lecture seule, minimum nécessaire |
| CE-06 | Accès ouvert | Julie : `POST`, `PUT` et `DELETE` sur `…/portail-partenaire/plans/{acces}`; `POST` d'une version du plan; `GET` du plan au dossier | 4xx à chaque écriture, le plan intact; 403 au dossier | Aucune écriture possible; rien d'autre du dossier |
| CE-07 | Accès ouvert | Paul (autre partenaire) : `GET /api/portail-partenaire/plans`, `GET …/plans/{acces}`, `GET …/plans/{inconnu}` | 200 sans aucun plan; 404; 404 | Aucune fuite d'existence entre partenaires |
| CE-08 | — | `GET …/plans/{psi}` par l'intervenante d'un autre établissement | 404 | Cloisonnement des établissements |
| CE-09 | Julie a lu le plan | `GET …/plans/{psi}` par l'intervenante | la lecture de Julie listée; `CONSULTER_UN_PLAN_PARTAGE` au journal, par Julie; la lecture consignée au plan de Louise (compte, version) | Tout accès d'un partenaire au plan est journalisé et visible |
| CE-10 | Accès ouvert | `POST …/acces/{acces}/retrait` puis Julie lit | 200, « RETIRE »; 404 | Retrait de l'accès |
| CE-11 | Accès ouvert; le type EÉSAD n'ouvre plus les plans partagés | Julie : `GET /api/portail-partenaire/plans` | 403 | Règles par type (ADR-0141) : refus par défaut |
