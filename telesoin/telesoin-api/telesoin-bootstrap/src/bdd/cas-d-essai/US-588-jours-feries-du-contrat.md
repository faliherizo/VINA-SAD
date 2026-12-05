# Cas d'essai — US-588 : jours fériés du contrat, tenus par l'exploitation (de bout en bout, PostgreSQL réel)

- **Exigences** : Devis 14.1 (soutien de 8 h à 17 h les jours ouvrables; délais en heures ouvrables), 14.8 (préavis
  de 20 et 30 jours ouvrables). Les jours fériés qui ne comptent pas sont ceux du contrat : la liste se tient sans
  redéploiement. Sécurité : refus par défaut, réservé à l'exploitation.
- **Décision** : ADR-0192.
- **Objet essayé** : `GET`/`POST /api/exploitation/jours-feries`, `DELETE /api/exploitation/jours-feries/{jour}`, et
  leur effet sur le préavis de `POST /api/exploitation/travaux-planifies`; application démarrée sur PostgreSQL
  (Testcontainers), chaînes de sécurité comprises. Les jours inscrits par un scénario lui appartiennent (année
  lointaine, ou jour retiré à la fin du scénario), pour qu'aucun délai d'un autre scénario n'en dépende.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/plateforme/jours-feries-du-contrat.feature`.
- **Autres preuves** : `JourFerieTest`, `CalendrierEtPlageTest`, `GererLesJoursFeriesTest`, contrat des ports
  (`JoursFeriesEnMemoireTest`, `JoursFeriesSurPostgresTest`), e2e `jours-feries.spec.ts`.

| Cas | Situation de départ | Requête | Réponse attendue | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | — | `POST` par l'exploitation d'un jour à venir, libellés français et anglais | 201; le jour figure à la liste, retirable; l'acte `INSCRIRE_UN_JOUR_FERIE` est journalisé | Inscription par l'exploitation |
| CE-02 | Des travaux de production annoncés aujourd'hui sont refusés, avec un premier début admis | `POST` d'un jour ouvrable de la semaine comme jour férié, puis la même annonce de travaux | Le premier début admis recule : le préavis saute le nouveau jour férié, sans redémarrage | 14.8 : jours ouvrables du contrat |
| CE-03 | Jour inscrit | `DELETE` du jour, puis de nouveau | 204, puis 404; l'acte `RETIRER_UN_JOUR_FERIE` est journalisé | Retrait par l'exploitation |
| CE-04 | Jour inscrit | `POST` du même jour | 422 | Un jour n'est férié qu'une fois |
| CE-05 | — | `POST`, puis `DELETE`, d'un jour déjà passé (le 1er janvier 2026, de la liste de départ) | 422, et le jour reste inscrit | Les délais déjà comptés ne se recomptent pas |
| CE-06 | — | `POST` sans libellé | 400 | Validation à la frontière |
| CE-07 | — | `GET` et `POST` par l'administration d'un établissement | 403; rien n'est inscrit | Réservé à l'exploitation |
| CE-08 | Liste de départ (Liquibase 244) | `GET` par l'exploitation | 200; la Fête nationale 2027 y figure avec son libellé anglais; la liste dit jusqu'à quand elle porte | Rien ne change au passage du réglage à la liste |
