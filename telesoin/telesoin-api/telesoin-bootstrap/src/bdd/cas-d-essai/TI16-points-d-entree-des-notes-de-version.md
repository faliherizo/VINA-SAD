# Cas d'essai — Lot TI 16 : points d'entrée des notes de version (de bout en bout, PostgreSQL réel)

- **Exigence** : Devis 15.3 — documentation en français fournie *préalablement* au déploiement en
  production, présentant nouveautés, modifications, impacts connus et actions attendues des
  utilisateurs ou administrateurs; sécurité : refus par défaut, réservé à l'exploitation.
- **Objet essayé** : `GET`/`POST /api/exploitation/notes-de-version`,
  `PUT /api/exploitation/notes-de-version/{note}`, `POST /api/exploitation/notes-de-version/{note}/publication`,
  et `GET /api/nouveautes` modifiée (champ `notesDeVersion`) (ADR-0038), application démarrée sur
  PostgreSQL (Testcontainers), filtres de sécurité compris. Les dates sont relatives au jour de la
  plateforme (America/Toronto); chaque scénario prend un numéro de version unique.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/plateforme/points-d-entree-des-notes-de-version.feature`.

| Cas | Situation de départ | Requête | Réponse attendue | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | — | `POST` par l'exploitation, parution aujourd'hui, effet dans 7 jours, une nouveauté et une action attendue | 201; `BROUILLON`, deux éléments | Rédaction des quatre rubriques par public |
| CE-02 | — | `POST` sans titre | 400 | Validation à la frontière |
| CE-03 | — | `POST` par l'administration d'un établissement | 403 | Réservé à l'exploitation |
| CE-04 | — | `POST` dont la parution est le jour de l'effet | 422 | Parution préalable à la date d'effet |
| CE-05 | Brouillon rédigé | `GET` par l'exploitation | 200; la liste contient le brouillon | Liste de l'exploitation, brouillons compris |
| CE-06 | — | `GET` par une intervenante | 403 | Refus par défaut |
| CE-07 | Brouillon rédigé | `PUT` avec un nouveau titre | 200; titre changé | Un brouillon se modifie |
| CE-08 | — | `PUT` d'une note inconnue | 404 | Note introuvable |
| CE-09 | Brouillon rédigé | `PUT` sans élément (liste absente) | 400 | Validation à la frontière |
| CE-10 | Brouillon rédigé | `PUT` par l'administration d'un établissement | 403 | Réservé à l'exploitation |
| CE-11 | Brouillon rédigé | `POST …/publication` par l'exploitation | 200; `PUBLIEE`; `GET /api/nouveautes` par un usager montre la note, `enVigueur` faux, ses deux éléments | Publiée avant l'effet, lisible de tous, à venir |
| CE-12 | — | `POST …/publication` d'une note inconnue | 404 | Note introuvable |
| CE-13 | Brouillon rédigé | `POST …/publication` par l'administration d'un établissement | 403 | Réservé à l'exploitation |
| CE-14 | Note publiée | `POST …/publication` de nouveau | 422 | Une note publiée est figée |
| CE-15 | Note publiée | `PUT` | 422 | Une note publiée ne se réécrit pas |
| CE-16 | Brouillon rédigé | `GET /api/nouveautes` par un usager | 200; le brouillon n'y est pas | Un brouillon ne paraît pas |
