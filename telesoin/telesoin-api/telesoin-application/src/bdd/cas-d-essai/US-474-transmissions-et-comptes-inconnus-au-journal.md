# Cas d'essai — US-474 : notifications de l'ordonnanceur au journal d'utilisation; tentatives sur compte inconnu

- **Exigences** : Devis 16.13 et 18.13 — journaliser les transmissions et les authentifications.
- **Objets essayés** : `TraceDesNotifications` (application), `OuvrirUneSession` › compte inconnu,
  `JournalDesAuthentifications.compteInconnu`, `RegistreDesTentativesInconnues` (Liquibase 155).
- **Fonctionnalités** : `src/bdd/resources/bdd/application/notification/transmissions-au-journal.feature` (CE-01, CE-02);
  `telesoin-bootstrap/src/bdd/resources/bdd/points-d-entree/plateforme/comptes-inconnus.feature` (CE-03, PostgreSQL).
- **Autres preuves** : `TraceDesNotificationsTest`, `NotificationsSurPostgresTest` (journal des transmissions relu en
  base), `TentativesSurCompteInconnuSurPostgresTest` (CE-04 à CE-06), `JournalDesAuthentificationsAuJournalTest`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Un avis à remettre par l'application | Le relais le livre | Une entrée `TRANSMETTRE_UNE_NOTIFICATION`, auteur « ordonnanceur », canal | Transmission journalisée |
| CE-02 | Un avis que le canal refuse définitivement | Le relais le tente | Aucune entrée de transmission | Seul ce qui est remis est une transmission |
| CE-03 | Personne ne porte l'identifiant « fantome » | Connexion par mot de passe | Refus; registre d'exploitation : « fantome » consigné; aucun journal d'établissement | Sans imputation |
| CE-04 | Identifiant inconnu, saisi deux fois avec casse et espaces différents | Deux connexions | Deux tentatives, même empreinte HMAC, l'identifiant n'apparaît nulle part | Rapprochable sans le conserver |
| CE-05 | Registre rempli | Modifier, supprimer, tronquer, changer la clé | Refus « ajout seul » | Registre inaltérable |
| CE-06 | Tentative de plus de 13 mois | Suppression | Admise | Épuration au-delà de 12 mois |
