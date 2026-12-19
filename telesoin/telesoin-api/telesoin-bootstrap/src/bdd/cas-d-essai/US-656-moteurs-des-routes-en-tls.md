# Cas d'essai — US-656 : moteurs des routes et cartographie joints en TLS, clair refusé en production

- **Exigence** : annexe T § 16.9 et pièce G-11 § 3 de la soumission — « tous les flux internes chiffrés en TLS »;
  pièce G-03 § 4. Écart relevé : l'API joignait OSRM, VROOM et Nominatim en `http://`.
- **Objets essayés** : `ConfigurationDesRoutes` (client limité à l'autorité interne, `telesoin.routes.autorite`),
  `ConfigurationDesRoutes.Adresses`, `GardeDesLiensInternes`, `ConfigurationDesLiensInternes`; relais TLS
  `itineraires-tls`, `optimiseur-tls`, `geocodeur-tls` du docker-compose et conteneurs `relais-tls` de la cartographie
  du chart — ADR-0277.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/plateforme/liens-internes-en-tls.feature`
  (US-656 CE-01 et CE-02).
- **Autres preuves** : `ConfigurationDesRoutesTest` (client sous l'autorité interne, adresses),
  `GardeDesLiensInternesTest` (moteurs en clair refusés), `deploiement/pipeline/politique-azure.test.mjs`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Production (TLS exigé), un moteur des routes en `http://` | L'application démarre | Refus nommant « moteurs des routes (cartographie) » | Production jamais en clair vers la cartographie |
| CE-02 | Production, les trois moteurs en `https://` (relais TLS) | L'application démarre | Démarrage admis | Configuration chiffrée admise |
