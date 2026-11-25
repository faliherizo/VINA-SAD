# Cas d'essai — US-452 : volets du dossier de santé sous les règles de consignation (points d'entrée, PostgreSQL)

- **Exigence** : Devis 4.1 — documenter selon son rôle et son champ d'exercice, y compris les problèmes de santé,
  les allergies, la médication et les consultations.
- **Objet essayé** : `PUT /api/consignation/regles/{nature}/volet`, `POST /api/usagers/{u}/sante/…`,
  `GET /api/sante/volets-permis`, dans l'application démarrée sur PostgreSQL (Testcontainers, Liquibase 141).
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/exercice/consignation-du-dossier-de-sante.feature`.

Établissement neuf; « inf-… » reconnue « INFIRMIERE », « ts-… » reconnue « TRAVAILLEUR_SOCIAL »; un usager suivi.
Aucune règle n'est semée.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-45 | — | `GET /api/sante/volets-permis` par la travailleuse sociale | 200; les quatre volets permis | Sans règle, la permission seule décide |
| CE-46 | Volet `PROBLEME_DE_SANTE` réservé à « INFIRMIERE » (`PUT …/regles/PROBLEME_DE_SANTE/volet`, 200) | `POST /api/usagers/{u}/sante/problemes` par la travailleuse sociale, puis par l'infirmière | 403 « tenir la liste des problèmes de santé »; puis 201 | Vérifié au serveur à la création |
| CE-47 | Même règle; problème consigné par l'infirmière | `POST …/problemes/{p}/resolution` et `…/erreur` par la travailleuse sociale | 403; 403 | Vérifié à la rectification et au retrait |
| CE-48 | Volet `ALLERGIE` réservé à « INFIRMIERE » | `POST …/allergies/aucune-connue` par la travailleuse sociale | 403 « tenir le volet allergique » | 4.1 pour les allergies |
| CE-49 | Volets `MEDICATION` et `CONSULTATION` réservés à « INFIRMIERE » | `POST …/medication` et `POST …/consultations` par la travailleuse sociale | 403; 403 | 4.1 pour la médication et les consultations |
| CE-50 | Volet `PROBLEME_DE_SANTE` réservé à « INFIRMIERE » | `GET /api/sante/volets-permis` par la travailleuse sociale, puis par l'infirmière | Problèmes non permis; puis permis | L'écran ne propose que ce qui est permis |
| CE-51 | — | `PUT /api/consignation/regles/ALLERGIE/PENICILLINE` | 422 « le volet entier » | Référence vérifiée contre le catalogue |
