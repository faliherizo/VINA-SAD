# Cas d'essai — US-586 : points d'entrée des travaux planifiés et du bandeau (de bout en bout, PostgreSQL réel)

- **Exigences** : Devis 14.8 (préavis de 20 jours ouvrables en Test/Formation, 30 en Production), 17.1 (fenêtres
  exclues du calcul de disponibilité : avis de 7 jours civils, 4 h par mois), 13.8 (l'exploitation agit sur les
  locataires; changements et travaux planifiés au rapport opérationnel). Sécurité : refus par défaut, réservé à
  l'exploitation, sauf le bandeau, ouvert à toute personne connectée.
- **Décision** : ADR-0187.
- **Objet essayé** : `GET`/`POST /api/exploitation/travaux-planifies`,
  `POST /api/exploitation/travaux-planifies/{fenetre}/annulation`, `GET /api/exploitation/travaux-planifies/exclusions`,
  `GET /api/travaux-annonces`; application démarrée sur PostgreSQL (Testcontainers), chaînes de sécurité comprises.
  Les instants sont relatifs à l'heure courante; les fenêtres exclues tombent dans un mois lointain propre au
  scénario, pour que le plafond d'un scénario ne croise pas celui d'un autre.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/travaux/points-d-entree-des-travaux-planifies.feature`.
- **Autres preuves** : `PolitiqueDesTravauxTest`, scénarios du domaine (`US-586-travaux-planifies-et-preavis.md`),
  `PlanifierLesTravauxTest`, `TravauxPlanifiesSurPostgresTest`, e2e `travaux-planifies.spec.ts`.

| Cas | Situation de départ | Requête | Réponse attendue | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Établissement sans contact | `POST` par l'exploitation, production, dans un mois lointain, exclue du calcul | 201; `PLANIFIEE`; l'établissement figure parmi ceux sans contact; l'acte `PLANIFIER_DES_TRAVAUX` est journalisé | Inscription et avis consigné |
| CE-02 | — | `POST` sans motif | 400 | Validation à la frontière |
| CE-03 | — | `POST` par l'administration d'un établissement | 403 | Réservé à l'exploitation (13.8) |
| CE-04 | — | `POST` en production qui commence dans 3 jours, hors urgence | 422 | Avis trop tardif (14.8) |
| CE-05 | 3 h déjà exclues ce mois-là | `POST` de 90 min exclues le même mois | 422 | Plafond de 4 h par mois (17.1) |
| CE-06 | Fenêtre inscrite | `POST …/annulation`, puis de nouveau | 200 `ANNULEE`, puis 422 | Une fenêtre s'annule une fois |
| CE-07 | — | `POST …/annulation` d'une fenêtre inconnue | 404 | Ressource introuvable |
| CE-08 | Travaux urgents en essai et formation demain, pour l'établissement de l'intervenante | `GET /api/travaux-annonces` par l'intervenante | 200; la fenêtre y figure | Bandeau dans l'application |
| CE-09 | 3 h exclues ce mois-là | `GET …/exclusions?environnement=PRODUCTION&mois=…` | 200; 180 minutes exclues | Source du rapport de disponibilité (17.1) |
| CE-10 | — | `GET …/exclusions` avec un mois illisible | 400 | Validation à la frontière |
