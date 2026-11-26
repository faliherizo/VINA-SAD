# ADR-0131 — Temps réel multi-instance par un courtier externe, liens internes en TLS, poste limité au 443 éprouvé

- **Statut** : Proposé
- **Date** : 2026-11-26
- **Exigences** : Devis **6.7** (et toute ligne citant ADR-0022 : « courtier temps réel en mémoire, une seule
  instance »), **16.9** (TLS 1.2+ : ClamAV et API du serveur média restaient en clair), **23.5** et **23.10**
  (démonstration derrière un pare-feu limité au 443)
- **S'appuie sur** : ADR-0022 (voie temps réel authentifiée), ADR-0048 (relais TURN sur 443/TLS), ADR-0049 (haute
  disponibilité de l'API), ADR-0094 (antivirus), ADR-0107 (relais TLS public, certificats d'essai), ADR-0116 (TLS vers
  la base)
- **Migration** : aucune
- **Stories** : US-510 (temps réel multi-instance), US-511 (liens internes en TLS), US-512 (poste limité au 443)

## Contexte et problème

1. **Temps réel.** La voie STOMP/WebSocket (ADR-0022) reposait sur le courtier en mémoire de Spring : chaque instance
   ne remet qu'aux connexions qu'elle sert. Derrière un répartiteur, deux participants servis par deux instances ne
   se voyaient pas; une notification émise par l'instance B n'atteignait pas l'utilisateur connecté à A. Les sessions,
   verrous et quotas étaient déjà partagés (ADR-0049) : le temps réel était le dernier état propre à une instance.
2. **Liens internes en clair.** `clamd` n'offre pas TLS; LiveKit servait sa signalisation et son API (Twirp) en HTTP
   sur 7880. ADR-0116 les avait laissés « en clair, dans le réseau interne de la pile ».
3. **Pare-feu 443.** Le relais TURN sur 443/TLS (ADR-0048) et le relais TLS public (ADR-0107) étaient éprouvés
   séparément; la démonstration d'un poste qui n'a que le 443 sortant était déclarée « non faisable ici ».

## Décision

### 1. Courtier des diffusions : une donnée d'exploitation (US-510)

- Port `CourtierDesDiffusions` (infrastructure, voie temps réel) et deux adaptateurs : `CourtierEnMemoire` (défaut,
  poste seul, inchangé) et `RelaisVersUnCourtierExterne` (relais STOMP de Spring, client TCP Reactor Netty).
  `ConfigurationDuCourtierTempsReel` choisit par `telesoin.tempsreel.courtier.hote` : vide → en mémoire; renseigné →
  relais. Les trois gardes d'ADR-0022 (identité de la session, autorisation des abonnements, revalidation de chaque
  diffusion) ne changent pas : elles s'exécutent dans chaque instance, pour les connexions qu'elle sert.
- **Files individuelles entre instances** : le registre des utilisateurs est diffusé
  (`/topic/telesoin-registre-des-utilisateurs`) et une file dont le destinataire n'est pas connecté localement est
  rediffusée (`/topic/telesoin-destinataires-distants`). Un client ne peut s'abonner à ces destinations :
  `AutorisationDesDestinations` refuse tout `/topic` hors des fils de dossiers.
- **Courtier retenu au bac à sable : ActiveMQ Artemis 2.40** (image officielle Apache), STOMP seulement. Profil
  `courtier` du docker-compose (`docker compose --profile courtier up --scale api=2`).
- **Lien vers le courtier en TLS** (Devis 16.9) : même schéma que les autres liens internes (§2), port 61614.

### 2. Liens internes en TLS : relais TLS de service, boucle locale (US-511)

- **Schéma commun** : le service n'écoute en clair que sur sa **boucle locale**; un relais TLS (nginx `stream`,
  `outils/tls/relais-tls-de-service.*`) **partage son espace réseau** (`network_mode: service:<service>`) et ouvre le
  seul port joignable, en TLS 1.2/1.3, suites ECDHE + AEAD (mêmes réglages que le relais public d'ADR-0107).
  Certificats signés par l'autorité des liens internes (au bac à sable, `generer-certificats-d-essai.sh`, qui couvre
  désormais `clamav`, `media` et `courtier-temps-reel`).
- **ClamAV** : `clamd-sur-boucle-locale.sh` fixe `TCPAddr 127.0.0.1`; `clamav-tls` ouvre le 3311.
  `AnalyseurClamAv` reçoit un `CanalVersLeService` : `CanalTls` (autorité `telesoin.antivirus.clamav.autorite`,
  TLS 1.3/1.2, `endpointIdentificationAlgorithm=HTTPS` — nom d'hôte vérifié —, poignée de main sous le délai de
  connexion) ou `CanalEnClair` (développement). Un certificat refusé donne « non analysé », comme un service injoignable
  (contrat du port inchangé, ADR-0094).
- **Serveur média** : LiveKit `--bind ${TELESOIN_MEDIA_LIAISON}` (127.0.0.1 hors du poste de développement);
  `media-tls` ouvre le 7443. Le relais TLS public (profil `tls`) relaie `/rtc` vers `https://media:7443`,
  certificat vérifié contre l'autorité des liens internes (`proxy_ssl_verify`), nom compris : la signalisation passe
  par la **même origine et le même 443** que l'application. L'API de Télésoin n'appelle pas l'API du serveur média (elle
  signe les jetons) : c'est le port de signalisation et d'administration que l'on chiffre.
- **Courtier temps réel** : Artemis `--host 127.0.0.1`; `courtier-temps-reel-tls` ouvre le 61614. Le client Reactor
  Netty du relais n'admet que l'autorité des liens internes (`JdkSslContext`, TLS 1.3/1.2) et exige le nom.
- **Garde** : `GardeDesLiensInternes` (`telesoin.liens-internes.tls-exige`, vrai en `prod`) refuse le démarrage si
  l'antivirus ou le courtier, utilisés, n'ont pas d'autorité — comme `GardeDuTransportVersLaBase` pour la base.

### 3. Poste limité au 443, au bac à sable (US-512)

- `bac-a-sable/pare-feu-443` : poste simulé (Chromium de Playwright 1.62.1), pare-feu **iptables du poste** — sortie
  refusée sauf TCP/443 (boucle locale permise : résolveur de Docker) —, autorité d'essai inscrite au magasin NSS du
  navigateur (aucune option d'indulgence TLS).
- `PareFeuLimiteAu443Test` y parcourt, par le seul 443 : l'interface (nginx et en-têtes livrés), l'API (session par mot
  de passe), le WebSocket temps réel (STOMP, diffusion reçue), la visio (signalisation `/rtc` par le relais TLS, média
  par coturn en TLS sur 443, adresse IP dédiée — option d'ADR-0048), et vérifie que les autres ports sont injoignables.

## Options écartées

- **RabbitMQ (greffon STOMP)** : ses destinations `/topic/<nom>` n'admettent pas de `/` dans le nom
  (`/topic/usagers/{id}/messages` est refusé); il faudrait passer les destinations au séparateur `.` dans l'API,
  l'interface et le mobile, et dans les gardes d'autorisation — un changement de contrat pour un choix d'exploitation.
  Artemis accepte les destinations telles quelles.
- **Diffusion par PostgreSQL (LISTEN/NOTIFY)** : aucune infrastructure de plus, mais charge limitée à 8 000 octets,
  livraison sans file et un adaptateur maison à la place du relais standard de Spring.
- **TLS natif d'Artemis** (accepteur `sslEnabled`) : possible, mais un schéma différent par service; le relais TLS de
  service est le même pour clamd (qui n'a pas TLS), LiveKit et Artemis, et ses réglages sont ceux du relais public.
- **Garder le clair « dans le réseau interne »** : contraire au 16.9 dès que le réseau interne est partagé
  (hébergeur, autres conteneurs); et la séparation par réseau ne protège pas d'un conteneur compromis.
- **Pare-feu par isolation réseau seulement** (réseau Docker interne) : le relais y exposerait encore son 8080; le
  pare-feu du poste par iptables est ce qu'un poste d'organisme applique réellement (port de destination).

## Conséquences

- Preuves : `TempsReelSurPlusieursInstancesTest` (deux applications complètes, même base, même Artemis en TLS :
  diffusion B → abonné A, notification individuelle B → A et à elle seule, cloisonnement, 401 sans session, envoi
  direct refusé, autre autorité refusée et clair fermé), `AntivirusEnTlsTest` (clamd réel : EICAR par TLS, clair
  fermé, autre autorité et autre nom refusés, TLS 1.1 refusé), `ServeurMediaEnTlsTest` (LiveKit réel : Twirp en TLS,
  401 sans jeton, clair fermé, autre autorité et autre nom refusés), `PareFeuLimiteAu443Test`, `CanalVersLeServiceTest`,
  `CourtierDesDiffusionsTest`, `GardeDesLiensInternesTest`, `ConfigurationAntivirusTest`, `RelaisTlsTest`;
  BDD US-510, US-511.
- Le poste de développement est inchangé par défaut (courtier en mémoire, LiveKit en clair sur 7980); la production
  doit renseigner `TELESOIN_MEDIA_LIAISON=127.0.0.1`, les autorités, et — avec plusieurs instances —
  `TELESOIN_TEMPSREEL_COURTIER_*` (guide de déploiement).
- La présence en ligne (`RegistreDePresenceEnMemoire`) reste propre à chaque instance : un utilisateur connecté à A
  paraît hors ligne pour B tant qu'il n'y est pas connecté; aucune exigence du devis ne la vise.
- Restent hors logiciel (⛔) : courtier et autorité interne de l'hébergeur (produit, haute disponibilité du courtier),
  hébergement réel derrière le pare-feu de l'organisme, adresses IP et SNI publics du 443 (ADR-0048), approbation des
  exceptions déclarées par l'organisme.
