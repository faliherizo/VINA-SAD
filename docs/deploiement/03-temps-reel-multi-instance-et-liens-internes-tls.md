# Temps réel sur plusieurs instances, liens internes en TLS, poste limité au 443

*Chapitre d'exploitation. Public : personne chargée d'exploiter la plateforme — faire servir l'API par plusieurs
instances, chiffrer les liens entre services de la pile, vérifier qu'un poste de l'organisme limité au 443 travaille.*

| | |
|---|---|
| **Date** | 2026-11-26 |
| **Décision** | [ADR-0131](../XX977349-261102/analyse/05_gouvernance/adr/ADR-0131-temps-reel-multi-instance-liens-internes-tls-et-poste-limite-au-443.md) — US-510 à US-512 |
| **Exigences** | Devis 6.7 (temps réel, ADR-0022) · 16.9 (TLS 1.2+) · 23.5, 23.10 (pare-feu limité au 443) |
| **Outils** | `telesoin/outils/tls/` (relais TLS de service, clamd sur boucle locale) · profil `courtier` de `telesoin/docker-compose.yml` · `telesoin/bac-a-sable/pare-feu-443/` |
| **Essais** | `TempsReelSurPlusieursInstancesTest`, `AntivirusEnTlsTest`, `ServeurMediaEnTlsTest`, `PareFeuLimiteAu443Test`, `RelaisTlsTest` (module `telesoin-bootstrap`, `mvn verify`) |

> **Ce qui est éprouvé, et où.** Chaque procédure ci-dessous est exécutée par les essais nommés, en bac à sable :
> ActiveMQ Artemis tient lieu du courtier de l'hébergeur, l'autorité d'essai tient lieu de son autorité interne, un
> conteneur Chromium derrière iptables tient lieu du poste de l'organisme. Hébergement réel, adresses et SNI publics du
> 443, approbation des exceptions par l'organisme : hors logiciel.

---

## 1. Principe

| Lien | Avant | Maintenant |
|---|---|---|
| Diffusions temps réel entre instances | Courtier en mémoire : une instance seule | Relais STOMP vers un courtier partagé (Artemis), en TLS |
| API → antivirus (`clamd`) | TCP en clair, 3310 | `clamd` sur sa boucle locale; relais TLS `clamav-tls`, 3311, certificat et nom vérifiés |
| Navigateur / relais public → serveur média (signalisation, API) | HTTP/WS en clair, 7880 | LiveKit sur sa boucle locale; relais TLS `media-tls`, 7443; `/rtc` par le relais public sur le 443 |

Le **relais TLS de service** (`outils/tls/relais-tls-de-service.nginx.conf` et `.conf.stream-template`) partage
l'espace réseau de son service (`network_mode: service:<service>`) : le service n'écoute en clair que sur
`127.0.0.1`, et le seul port joignable depuis le réseau de la pile est le port TLS (TLS 1.2/1.3, suites ECDHE +
AEAD). Les certificats sont signés par **l'autorité des liens internes** : au bac à sable, celle que produit le
service `certificats-d-essai` (noms `clamav`, `media`, `courtier-temps-reel`); en production, l'autorité interne de
l'hébergeur — seuls les fichiers du volume `/certificats` changent.

## 2. Antivirus en TLS (par défaut)

Rien à faire : la pile démarre `clamav` sur sa boucle locale (`clamd-sur-boucle-locale.sh`) et `clamav-tls`; l'API
reçoit `TELESOIN_ANTIVIRUS_CLAMAV_PORT=3311` et `TELESOIN_ANTIVIRUS_CLAMAV_AUTORITE=/certificats/ca.crt`. Sous le
profil `prod`, l'API **refuse de démarrer** si l'antivirus est désigné sans autorité (`GardeDesLiensInternes`).

Vérifier :

```bash
docker compose exec api sh -c 'nc -z -w 3 clamav 3310 || echo "3310 fermé : bien"'
docker compose run --rm certificats-d-essai sh -c \
  'openssl s_client -connect clamav:3311 -verify_hostname clamav -CAfile /certificats/ca.crt -brief </dev/null'
```

## 3. Serveur média en TLS

Dans le `.env` de tout environnement autre que le poste de développement :

```bash
TELESOIN_MEDIA_LIAISON=127.0.0.1           # LiveKit n'écoute plus en clair hors de sa boucle locale
TELESOIN_MEDIA_ADRESSE=wss://telesoin.example.ca   # signalisation par le relais public (profil « tls »), même 443
```

Le relais public (`relais-tls.conf.template`, profil `tls`) relaie `/rtc` vers `https://media:7443`
(`TELESOIN_TLS_MEDIA_AMONT`), certificat vérifié contre `/certificats/ca.crt`, nom compris. Sans relais public,
`TELESOIN_MEDIA_ADRESSE=wss://<hôte>:7443` joint `media-tls` directement (son certificat doit alors couvrir ce nom).
La politique de contenu de l'interface admet la même origine (`connect-src 'self'`) : `TELESOIN_MEDIA_ORIGINE` peut
rester vide dans ce cas. Le média lui-même (DTLS-SRTP) passe par 30300/UDP, 7981/TCP, ou le relais TURN/TLS 443
(ADR-0048).

## 4. Plusieurs instances de l'API : le courtier temps réel

```bash
# .env
TELESOIN_TEMPSREEL_COURTIER_HOTE=courtier-temps-reel
TELESOIN_TEMPSREEL_COURTIER_MOT_DE_PASSE=<secret>      # hors du dépôt
docker compose --profile courtier up -d --scale api=2
```

- `courtier-temps-reel` : ActiveMQ Artemis 2.40, STOMP seulement, accepteurs et console sur `127.0.0.1`;
  `courtier-temps-reel-tls` ouvre le 61614 en TLS.
- Chaque instance relaie `/topic` et `/queue` vers le courtier; le registre des utilisateurs connectés et les files
  individuelles (`/user/queue/...`) sont diffusés entre instances : un message ou une notification émis par une
  instance parvient aux connexions de toutes les autres.
- Les gardes de la voie (session, autorisation des abonnements, revalidation de chaque diffusion — ADR-0022) restent
  appliquées par l'instance qui sert la connexion.
- Le nginx de l'interface résout `api` vers toutes les instances au démarrage et les sert à tour de rôle; les
  sessions sont en base (ADR-0049). Redémarrer `ui` après un changement du nombre d'instances.
- Sous le profil `prod`, l'API refuse de démarrer si le courtier est désigné sans autorité.
- En production, le courtier, sa haute disponibilité (paire primaire/secours d'Artemis ou service géré) et son
  autorité relèvent de l'hébergeur : seules les variables `TELESOIN_TEMPSREEL_COURTIER_*` changent.

## 5. Poste limité au 443 : la démonstration

`telesoin/bac-a-sable/pare-feu-443/` contient le poste simulé : Chromium de Playwright, pare-feu **iptables** qui
refuse toute sortie sauf TCP/443, autorité d'essai inscrite au magasin du navigateur. `PareFeuLimiteAu443Test`
(`mvn -o verify -pl telesoin-bootstrap -am -Dit.test=PareFeuLimiteAu443Test` ou `-Dtest=PareFeuLimiteAu443Test`)
y exécute `parcours.mjs` :

1. l'interface sur `https://relais.essai/` (HSTS);
2. l'API : ouverture de session, lecture de la session;
3. le temps réel : WebSocket STOMP sur `/ws/telesoin`, diffusion reçue;
4. la visio : signalisation LiveKit sur `/rtc` (même 443), micro publié; le média passe par coturn en TLS sur le
   443 d'une adresse IP dédiée (option « IP dédiée » de la fiche réseau, ADR-0048), ce que coturn journalise;
5. le pare-feu : média direct (7981, 7443), HTTP 8080 du relais et API injoignables.

Ce qui reste à faire sur l'hébergement réel (⛔ hors logiciel) : IP dédiée au relais TURN ou aiguillage SNI du 443
(hébergeur), noms et certificats publics (E-13), démonstration chez l'organisme derrière son propre pare-feu, et
approbation des deux exceptions déclarées (fiche réseau §10).
