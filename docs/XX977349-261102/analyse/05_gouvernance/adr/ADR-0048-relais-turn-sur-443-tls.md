# ADR-0048 — Relais TURN sur 443/TLS, annoncé par l'API avec le jeton d'appel

- **Statut** : Proposé
- **Date** : 2026-11-20
- **Exigences** : Devis 23.5 (aucune désactivation ni contournement des fonctions de sécurité des
  postes), 23.10 (liste complète des prérequis réseau, sans exposition générale)
- **Lot** : TI 17 — réseau client
- **Prolonge** : la décision « SFU LiveKit avec jeton signé côté serveur » (`docs/communication.md`,
  §choix), qui n'a pas d'ADR propre; ADR-0022 (identité de la voie temps réel)

## Contexte et problème

Les appels audio et vidéo passent par LiveKit 1.9. La signalisation emprunte le 443 (WebSocket
`wss://<domaine>/media`, relayé par nginx), mais le **média** joint le serveur directement, sur
**30300/UDP** ou, en repli, **7981/TCP** (`media/livekit.yaml`, `docker-compose.yml`). Le relais
TURN intégré de LiveKit était désactivé (`turn.enabled: false`).

Un poste d'établissement dont le pare-feu n'ouvre que le 443 sortant — cas courant dans le réseau
de la santé — voyait donc l'appel « en cours » sans image ni son. La seule réponse était de demander
à l'organisme d'ouvrir deux ports non standard : c'est exactement l'exception que le Devis 23.5
demande de déclarer et de faire approuver, et l'« ouverture particulière » que 23.10 interdit
d'exiger.

## Facteurs de décision

- Un poste limité au **443 sortant en TLS** doit joindre un appel, sans règle de pare-feu propre à
  la solution, sans extension, sans droit administratif.
- **Aucun secret n'atteint le client** : le secret du relais reste au serveur; le client ne reçoit
  que des identifiants éphémères, propres à la personne, et seulement après que le domaine a
  vérifié son droit d'entrer dans l'appel.
- Les postes qui ont l'UDP gardent le chemin direct (latence, charge du relais).
- La règle « le domaine décide, le serveur média ne sait rien » ne doit pas changer.
- Une configuration incomplète doit **empêcher le démarrage**, non annoncer une voie qui ne
  fonctionne pas.

## Options envisagées

1. **coturn distinct, TLS seulement, identifiants éphémères calculés par l'API et remis avec le
   jeton d'appel; le client les passe à la connexion LiveKit** (retenue).
2. Relais TURN intégré de LiveKit (`turn.enabled`, `tls_port`, `external_tls`) : LiveKit remet
   lui-même les serveurs ICE dans sa réponse d'entrée.
3. `rtc.turn_servers` de LiveKit pointant vers un coturn : LiveKit relaie la liste au client.
4. Statu quo et exception déclarée (ouverture de 30300/UDP et 7981/TCP par l'organisme).

## Décision

Option 1.

- **Domaine** : `AccesRelaisMedia` (adresses `turn:`/`turns:`, utilisateur, mot de passe,
  expiration; mot de passe absent de `toString`) et `JetonAccesMedia.relais` (vide si aucun relais).
  `traverseUnPareFeuLimiteAu443()` dit si une adresse est `turns:<hôte>:443`.
- **Infrastructure** : `RelaisTurn` calcule les identifiants selon le mécanisme « TURN REST API »
  (`use-auth-secret` de coturn) : utilisateur `<expiration en secondes>:<participant>`, mot de passe
  `Base64(HMAC-SHA1(secret, utilisateur))`, valables **4 h** (le relais revérifie à chaque
  renouvellement d'allocation : une durée plus courte que l'appel couperait le son). HMAC-SHA1 est
  imposé par le protocole du relais. `EmetteurJetonAvecRelais` décore l'émetteur LiveKit : les accès
  ne partent qu'avec un jeton, donc après `PARTICIPER_A_UN_APPEL`.
- **Configuration** : `TELESOIN_RELAIS_ADRESSES` (vide = aucun relais, comportement inchangé) et
  `TELESOIN_RELAIS_SECRET` (≥ 32 octets). Adresses présentes sans secret, ou sans aucune adresse
  `turns:…:443` → l'API refuse de démarrer.
- **API** : `POST /api/appels` et `POST /api/appels/{id}/entree` portent `relais[]`
  (`adresses`, `utilisateur`, `motDePasse`, `expireA`). Ni la liste des appels ouverts, ni
  l'historique, ni la diffusion temps réel n'en portent.
- **Client web** : `ServiceAppels` passe `rtcConfig.iceServers` à `Room.connect` quand des relais
  sont annoncés, et **rien** sinon (une liste vide priverait la bibliothèque des serveurs ICE de
  LiveKit). La politique ICE reste `all` : l'UDP direct est préféré quand il passe.
- **Déploiement** : `docker-compose.relais.yml` (coturn 4.6.3, réseau de l'hôte) : TLS seulement
  (`--no-udp --no-tcp --no-dtls`, TLS 1.2 minimum), secret et domaine exigés, relais **borné au seul
  serveur média** (`--denied-peer-ip=0.0.0.0-255.255.255.255`, `--allowed-peer-ip=$TELESOIN_MEDIA_IP`),
  certificat monté hors du dépôt. Le relais intégré de LiveKit reste désactivé.

## Options écartées

- **Option 2** : le TURN/TLS intégré de LiveKit annonce ses identifiants dans sa propre signalisation;
  la liste ICE servie échappe alors à l'API et à ses essais, et l'écoute TLS sur 443 demande quand
  même une adresse dédiée ou un aiguillage, comme l'option 1. Elle reste une alternative valable si
  l'hébergeur préfère un composant de moins : le client n'aurait qu'à cesser de passer `rtcConfig`.
- **Option 3** : même défaut de vérifiabilité que l'option 2 pour la liste servie, et un secret de
  relais confié en plus au serveur média.
- **Option 4** : contraire à 23.5 et 23.10.

## Conséquences

- **Positives** : plus aucun port non standard à ouvrir **côté poste** (le 443 sortant suffit);
  identifiants à durée limitée, propres au participant, jamais le secret; démarrage refusé sur une
  configuration incomplète; comportement inchangé tant que le relais n'est pas configuré.
- **Négatives / à surveiller** : un composant de plus à exploiter (certificat, mises à jour coturn);
  le trafic relayé passe par TCP/TLS (latence et perte supérieures à l'UDP direct) et consomme la
  bande passante du serveur; le relais doit pouvoir joindre `TELESOIN_MEDIA_IP:30300/UDP`.
- **Dépend de l'hébergeur** : rendre le relais joignable **sur le 443 public** — soit une adresse IP
  dédiée au relais (`TELESOIN_RELAIS_PORT_TLS=443`), soit un aiguillage SNI du 443 de l'hôte
  (passage TLS sans terminaison) vers 5349 —, le nom de domaine et son certificat, le pare-feu local
  entre conteneurs et ports d'allocation (49160-49200).
- **Non éprouvé ici** : aucun essai réel derrière un pare-feu limité au 443 n'a pu être fait dans
  cet environnement. Les essais automatisés vérifient la liste servie (adresses, identifiants
  recalculés, absence du secret, réservation au participant admis) et la transmission au client,
  pas la traversée réelle. Une démonstration sur l'hébergement cible (navigateur forcé en
  `iceTransportPolicy: relay`, ou poste derrière un pare-feu 443 seul) reste à produire.
- **Fiche** : `02_architecture/11_fiche_reseau_et_securite_des_postes.md` (23.10, déclaration 23.5).
