# Cas d'essai — US-559 : points d'entrée des heures autorisées CES/AAD (de bout en bout, PostgreSQL réel)

- **Exigence** : Devis 7.4 et 8.3, précisés par l'addenda 1 — Q27 : « CES/AAD : les **heures autorisées** sont
  représentées dans la solution; les heures réellement effectuées restent au Centre de traitement du CES/AAD, ni
  importées ni versées à I-CLSC. » Q37 : les services des partenaires incluent le CES et les EÉSAD. Sécurité : refus
  par défaut, cloisonnement des établissements (FONC-T01, Contrat 10.23).
- **Objet essayé** : `GET|POST /api/registre-usagers/{usager}/heures-autorisees` (`HeuresAutoriseesController`),
  ADR-0174, dans l'application démarrée sur PostgreSQL (Testcontainers).
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/usager/points-d-entree-des-heures-autorisees.feature`.
- **Prérequis** : un démon Docker (comme les autres essais `*SurPostgresTest`).
- **Situation de départ commune** : un établissement neuf, tous modules actifs; l'usagère Louise Tremblay inscrite au
  registre. Les jours sont pris au calendrier de l'établissement.

| Cas | Situation de départ | Requête | Réponse attendue | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | — | `POST …/heures-autorisees` 12 h par semaine de soins infirmiers, par l'intervenante | 201, en vigueur | Inscrire (droits de la fiche) |
| CE-02 | 12 h autorisées | `GET …/heures-autorisees` par le pilotage | 200, « Soins infirmiers » et la référence de la décision | Lire (droits de la fiche) |
| CE-03 | 12 h autorisées | `POST …/heures-autorisees` 15 h qui remplacent les 12 h | 201, les 12 h « REMPLACEE » | Remplacée plutôt que réécrite |
| CE-04 | — | `POST …/heures-autorisees`, jour illisible | 400 | Validation du format |
| CE-05 | — | `POST …/heures-autorisees` par le pilotage | 403 | Refus par défaut : le pilotage ne modifie pas la fiche |
| CE-06 | — | `GET …/heures-autorisees` d'un usager inconnu | 404 | Existence de l'usager |
| CE-07 | — | `POST …/heures-autorisees` de 169 h par semaine | 422, « On n'autorise pas plus d'heures que la période n'en compte. » | Règle métier dite en clair |
| CE-08 | 12 h autorisées | `GET …/heures-autorisees` depuis un autre établissement | 404 | Cloisonnement |
| CE-09 | — | `POST …/heures-autorisees` avec des « heures effectuées » | 201, la réponse ne porte aucune heure effectuée | Q27 : rien n'importe les heures effectuées |
