# Cas d'essai — US-511 : antivirus et API du serveur média joints en TLS, clair refusé

- **Exigence** : Devis 16.9 — reste « ClamAV (`clamd` sans TLS) et l'API du serveur média, en clair dans le réseau
  interne ».
- **Objets essayés** : `CanalVersLeService`, `CanalTls`, `CanalEnClair`, `AutoriteDesLiensInternes`,
  `AnalyseurClamAv`, `ConfigurationAntivirus`, `GardeDesLiensInternes`; `outils/tls/clamd-sur-boucle-locale.sh`,
  `outils/tls/relais-tls-de-service.*`, `--bind 127.0.0.1` de LiveKit, route `/rtc` de `relais-tls.conf.template`;
  services `clamav-tls` et `media-tls` du docker-compose — ADR-0131.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/plateforme/liens-internes-en-tls.feature` (CE-06 à CE-08).
- **Autres preuves** : `AntivirusEnTlsTest` (clamd réel en conteneur), `ServeurMediaEnTlsTest` (LiveKit réel en
  conteneur), `CanalVersLeServiceTest`, `ConfigurationAntivirusTest`, `GardeDesLiensInternesTest`, `RelaisTlsTest`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | clamd sur sa boucle locale, relais TLS (3311), certificat « clamav » | Analyse du fichier EICAR par `CanalTls` | Menace nommée « Eicar »; fichier sain : sain | Analyse réelle à travers TLS |
| CE-02 | CE-01 | Connexion en clair au 3310 depuis le réseau; INSTREAM en clair sur le 3311 | Port fermé; non analysé | Le clair est refusé |
| CE-03 | CE-01 | `CanalTls` avec une autre autorité; certificat de la bonne autorité pour un autre nom | Non analysé (certificat refusé; nom refusé) | Certificat et nom vérifiés |
| CE-04 | LiveKit `--bind 127.0.0.1`, relais TLS (7443) | `RoomService/ListRooms` signé, en TLS vérifié; sans jeton | 200; 401 | API du serveur média en TLS |
| CE-05 | CE-04 | HTTP en clair au 7880 depuis le réseau, ou au 7443; autre autorité; autre nom | Fermé / sans réponse; refusés | Clair refusé, certificat et nom vérifiés |
| CE-06 | Production, antivirus sans autorité | L'application démarre | Refus nommant l'antivirus | Production jamais en clair |
| CE-07 | Production, courtier temps réel sans autorité | L'application démarre | Refus nommant le courtier | Production jamais en clair |
| CE-08 | Production, liens chiffrés | L'application démarre | Démarrage admis | Configuration chiffrée admise |
| CE-09 | Relais TLS de service | Sonde TLS 1.1 | Alerte du relais | TLS 1.0 et 1.1 interdits |
