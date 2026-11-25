# Cas d'essai — US-473 : TLS vérifié entre l'API et PostgreSQL, clair refusé en production

- **Exigence** : Devis 16.9 — données sensibles en transit protégées par TLS 1.2 ou plus.
- **Objets essayés** : `GardeDuTransportVersLaBase`, `outils/sauvegarde/base/demarrer-la-base.sh`
  (`TELESOIN_BD_TLS=actif`), adresse JDBC de la pile — ADR-0116.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/plateforme/tls-vers-la-base.feature` (CE-04, CE-05).
- **Autres preuves** : `TlsVersLaBaseTest` (CE-01 à CE-03, CE-06, base de la pile en conteneur),
  `GardeDuTransportVersLaBaseTest`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Base de la pile, TLS actif, certificat d'essai | Connexion `verify-full` contre son autorité | Chiffrée, TLS 1.2 ou 1.3 | Chiffrement et authentification du serveur |
| CE-02 | CE-01 | Connexion `sslmode=disable` | Rejetée par la base | Le clair est refusé à tout client |
| CE-03 | CE-01 | Connexion `verify-full` contre une autre autorité | Refusée par le client | Un serveur usurpé n'est pas joint |
| CE-04 | Base qui accepte le clair | L'API démarre, TLS exigé | Refus « TLS 1.2 » | Production jamais en clair |
| CE-05 | Adresse JDBC en `sslmode=require` | L'API démarre, TLS exigé | Refus « verify-full » | Le nom du serveur est vérifié |
| CE-06 | CE-01 | Sonde TLS 1.1 | Alerte du serveur | TLS 1.0 et 1.1 interdits |
