# Cas d'essai — US-561 : points d'entrée de la médication en SAD (de bout en bout, PostgreSQL réel)

- **Exigence** : Devis 4.1 et 3.2, précisés par l'addenda 1 — Q40 : circuit pharmaceutique exclu (validation,
  préparation, distribution); inclus : documentation des **actes délégués liés à l'administration** et **suivi
  infirmier de la médication** (adhésion, effets secondaires, réactions ou allergies observées, interventions et
  suivis qui en découlent). Sécurité : refus par défaut, champ d'exercice vérifié au serveur, cloisonnement des
  établissements (FONC-T01, Contrat 10.23), lectures journalisées (16.13).
- **Objet essayé** : `GET /api/usagers/{usager}/sante/suivi-de-la-medication`,
  `POST …/suivi-de-la-medication/administrations`, `POST …/suivi-de-la-medication/observations`
  (`SuiviDeLaMedicationController`), ADR-0176, dans l'application démarrée sur PostgreSQL (Testcontainers).
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/sante/points-d-entree-de-la-medication-en-sad.feature`.
- **Prérequis** : un démon Docker (comme les autres essais `*SurPostgresTest`).
- **Situation de départ commune** : un établissement neuf, tous modules actifs; l'usagère Rita Tremblay inscrite, sa
  prise en charge ouverte, le Metoprolol 50 mg par voie orale consigné à son profil médicamenteux.

| Cas | Situation de départ | Requête | Réponse attendue | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | — | `GET …/suivi-de-la-medication` par l'intervenante | 200, le Metoprolol et les adhésions de l'établissement | Lecture du personnel soignant |
| CE-02 | — | `POST …/administrations`, prise prévue à 8 h | 201, la prise « A_FAIRE » | Prévoir une prise |
| CE-03 | Prise prévue à 8 h | `POST …/administrations`, prise donnée qui la documente | 201, la prise prévue « REALISEE » | Documenter une prise prévue |
| CE-04 | — | `POST …/administrations`, prise non donnée sans motif | 422, « Une prise non donnée dit pourquoi; elle n'a pas d'heure d'administration. » | Règle métier dite en clair |
| CE-05 | — | `POST …/administrations` par le pilotage | 403 | Refus par défaut : le pilotage lit, ne consigne pas |
| CE-06 | Voie orale réservée par l'administration au champ « infirmière » | `POST …/administrations`, prise donnée, par l'intervenante sans ce champ | 403, « ne vous permet pas de administrer un médicament par cette voie » | Acte délégué : champ d'exercice vérifié au serveur |
| CE-07 | — | `POST …/observations`, réaction « Urticaire » versée au volet et suite à ouvrir | 201; l'allergie est au volet allergique, la tâche d'origine « MEDICATION » est ouverte | Réaction versée à la fiche; suivi qui en découle |
| CE-08 | — | `POST …/observations`, adhésion « Refus de la personne » sans intervention | 422, « … appellent une intervention : dites ce qui a été fait. » | L'écart appelle une intervention |
| CE-09 | Une prise consignée pour Rita | `GET …/suivi-de-la-medication` depuis un autre établissement | 200, ni médicament, ni administration, ni suivi de Rita | Cloisonnement : les lectures ne franchissent pas l'établissement |
| CE-10 | — | `POST …/administrations` portant « validationPharmaceutique », « preparation », « distribution »; puis `POST …/suivi-de-la-medication/validations` | 201 sans aucun de ces champs; puis 4xx | Q40 : le circuit pharmaceutique est hors périmètre |
| CE-11 | — | `GET …/suivi-de-la-medication` | une trace « CONSULTER_LE_SUIVI_DE_LA_MEDICATION » au journal, l'usagère nommée | Lectures journalisées |
