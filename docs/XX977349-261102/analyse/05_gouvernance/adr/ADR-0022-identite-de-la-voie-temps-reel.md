# ADR-0022 — Identité de la voie temps réel : la session HTTP de la poignée de main, jamais la trame CONNECT

- **Statut** : Proposé
- **Date** : 2026-11-18
- **Exigences** : section 10.6 de l'avis (messagerie et appels en temps réel), FONC-S06 et FONC-S07
  (sessions des comptes détruits), cloisonnement par établissement (ADR-0001, ADR-0003), ADR-0007
  (permissions résolues)
- **Stories** : US-101, US-204

## Contexte et problème

### La faille

La voie temps réel (WebSocket + STOMP, point de terminaison `/ws/telesoin`) établissait l'identité
d'une connexion dans `IdentiteDeLaSessionStomp`, à partir des en-têtes `X-Telesoin-Utilisateur`,
`X-Telesoin-Etablissement` et `X-Telesoin-Roles` de la **trame STOMP CONNECT**. Ces en-têtes sont
écrits par le client. La poignée de main était ouverte (`/ws/**` en `permitAll`), dans tous les
profils, production comprise.

Concrètement, **n'importe quel client capable d'ouvrir un WebSocket vers le serveur — sans compte,
sans session —** pouvait :

- se déclarer n'importe quel utilisateur, de n'importe quel établissement, avec n'importe quels rôles
  (y compris `ROLE_TS_SUPER_ADMIN`);
- **écouter** le fil de messages, la signalisation d'appels et les notifications de **n'importe quel
  usager** : l'abonnement à `/topic/usagers/{id}/messages|appels|notifications` n'était soumis à
  aucun contrôle, il suffisait de connaître (ou d'énumérer à partir d'une fuite) l'identifiant;
- **écrire** au nom d'autrui par `/app/usagers/{id}/messages` : le cas d'utilisation appliquait bien
  consentement et titre d'accès, mais sur l'identité usurpée — un faux « intervenant » de
  l'établissement de l'usager passait;
- **injecter directement sur un sujet de diffusion** (`SEND /topic/usagers/{id}/messages`) : le
  courtier simple relaie à tous les abonnés ce qu'on lui adresse, sans enregistrement ni contrôle —
  un faux message de l'équipe soignante paraissait en direct sur l'écran de l'usager;
- apparaître « en ligne » au nom d'autrui dans le registre de présence.

Même un client honnête, enfin, n'obtenait pas les mêmes décisions qu'en HTTP : le contexte STOMP était
reconstitué **sans permissions résolues ni portée d'équipe** (`Set.of()`), si bien qu'un rôle
personnalisé (ADR-0007) était refusé en temps réel et accepté en HTTP.

### Historique

- La poignée de main avait été ouverte délibérément, avec un commentaire disant « ce n'est pas la
  cible; avec OpenID Connect, le témoin de session authentifiera la poignée de main ». La session
  HTTP à témoin `HttpOnly` (`EtablirLaSessionHttp`) a ensuite remplacé les en-têtes pour HTTP, mais
  la voie temps réel n'a pas suivi : la seule ligne qui devait changer ne l'a pas été.
- Le filtre `FiltreSessionEnVigueur` (FONC-S06, FONC-S07) refusait depuis peu la session d'un compte
  détruit… sur HTTP seulement : une connexion WebSocket déjà ouverte, ou une nouvelle connexion à
  identité déclarée, n'était pas concernée.

## Facteurs de décision

- L'identité ne vient jamais du client : même règle qu'en HTTP, sans exception de transport.
- Les décisions d'autorisation doivent être **identiques** à celles du HTTP (permissions résolues,
  portée d'équipe, consentement, cloisonnement).
- Un compte détruit perd sa voie temps réel comme ses requêtes.
- Refus par défaut des destinations.
- Le développement et les centaines d'essais automatisés reposent sur les en-têtes de développement
  (`telesoin.securite.entetes-de-developpement`); ils doivent continuer de fonctionner, sans rien
  ouvrir en production.

## Options envisagées

1. **Authentifier la poignée de main par la chaîne Spring Security (témoin de session), en faire le
   principal de la connexion, et ne plus lire la trame CONNECT du tout** (retenue).
2. Garder la lecture de la trame CONNECT en développement seulement, la session l'emportant.
   Écartée : rien ne l'exige — un client de développement peut poser ses en-têtes sur la requête de
   poignée de main, où `FiltreIdentite` les lit déjà selon la règle HTTP (« la session l'emporte ») —,
   et cela maintient un second chemin d'identité à éprouver et à garder fermé.
3. Jeton signé à usage unique remis par une adresse HTTP et présenté dans la trame CONNECT.
   Écartée pour le web : le témoin de session joint automatiquement à la poignée de main suffit, sans
   nouveau secret à émettre ni à exposer au script. À reconsidérer si un client non navigateur devait
   ouvrir la voie sans pouvoir porter de témoin (l'application mobile n'utilise pas le WebSocket :
   elle interroge par sondage, avec le même témoin de session, `credentials: 'include'`).
4. `spring-security-messaging` (`@EnableWebSocketSecurity`). Écartée pour l'instant : il impose un
   jeton anti-rejeu dans la trame CONNECT (nouveau contrat client) et n'apporte rien que les trois
   intercepteurs ci-dessous ne fassent, avec les mêmes cas d'utilisation que le HTTP.

## Décision

Option 1.

- **Poignée de main authentifiée** : `/ws/**` passe de `permitAll` à `authenticated()` dans
  `ConfigurationSecurite`. Le navigateur joint le témoin de session (même origine; le relais nginx
  et le mandataire de développement `proxy.conf.json` relaient `/ws`). `FiltreSessionEnVigueur`
  s'applique à cette requête comme aux autres : la poignée de main d'une session de compte détruit
  reçoit 401.
- **`PoigneeDeMainAuthentifiee`** (intercepteur + gestionnaire de poignée de main) range l'identité
  et en fait le *principal* de la connexion (`UtilisateurTempsReel`) :
  - identité de **session ouverte par connexion** (marquée par `EtablirLaSessionHttp.deposer`) —
    la seule en production, et elle l'emporte toujours;
  - sinon, en profil de développement uniquement, l'identité que `FiltreIdentite` a lue dans les
    en-têtes **de la requête de poignée de main** (pas de la trame CONNECT); elle ne désigne aucun
    compte;
  - sinon : 401, la voie ne s'ouvre pas (seconde barrière derrière la chaîne de sécurité).
  La marque de session est nécessaire parce qu'en développement la gestion de session de Spring
  Security range aussi en session l'identité des en-têtes.
- **`IdentiteDeLaSessionStomp`** ne lit plus aucun en-tête : à chaque CONNECT, SUBSCRIBE et SEND, il
  exige le principal authentifié et, pour une identité de session, **relit le compte**
  (`ComptesEnVigueur`) — un compte détruit pendant la connexion ne demande plus rien.
- **`AutorisationDesDestinations`** — refus par défaut :
  - SUBSCRIBE à `/user/**` (files individuelles, résolues par le courtier vers la session même);
  - SUBSCRIBE à `/topic/usagers/{id}/(messages|appels|notifications)` décidé par le cas
    d'utilisation **`SuivreUnDossierEnDirect`** : le dossier doit être de l'établissement de la
    session (registre ou épisode ouvert, lus cloisonnés), puis le titre d'accès `CONSULTER` est exigé
    par la même `PorteeDuDossier` que la lecture HTTP du fil. La vérification d'établissement est
    indispensable ici : un sujet ne lit rien en base, alors que par HTTP le fil d'un usager d'ailleurs
    revient simplement vide;
  - toute autre destination d'abonnement est refusée (y compris la forme résolue
    `/queue/...-user<session>`);
  - SEND admis vers `/app/**` seulement.
- **Contexte d'autorisation** : `FournisseurContexte.de(UtilisateurTelesoin)` résout permissions et
  portée exactement comme pour une requête HTTP; `MessagerieWebSocketController` et
  `AutorisationDesDestinations` l'utilisent.
- **Clients** : le client web (`service-temps-reel.ts`) n'envoie plus aucun en-tête d'identité dans
  la trame CONNECT, dans aucun environnement. Le client mobile n'ouvre pas de WebSocket : aucun
  changement.
- **Correctif connexe** : `ChargementDesRoles` toléré aux semailles concurrentes — deux trames d'une
  même connexion résolvent désormais leurs permissions en parallèle, et la seconde heurtait l'unicité
  du code de rôle d'un établissement jamais semé.

## Conséquences

### Positives

- Plus aucune identité déclarée par le client n'est lue, en aucun profil; usurpation, écoute et
  injection décrites ci-dessus sont fermées.
- Décisions temps réel identiques aux décisions HTTP (permissions dynamiques, portée d'équipe).
- Un compte détruit perd sa voie à sa trame suivante, et ne peut plus en ouvrir.

### Négatives et limites connues (à faire valider)

- **Diffusions sur un abonnement déjà accordé** : un compte détruit ne peut plus rien demander, mais
  une connexion restée ouverte continue de **recevoir** les diffusions des sujets auxquels il s'était
  abonné avant la destruction, jusqu'à sa déconnexion. Fermer activement les connexions d'un compte
  détruit (registre session → connexion, fermeture à la destruction) est une suite possible.
- **Expiration de la session HTTP** : une connexion WebSocket ouverte survit à l'expiration de la
  session HTTP qui l'a authentifiée (le compte, lui, reste relu). Même suite possible, ou
  Spring Session.
- **Retrait d'un consentement** : il s'applique aux nouveaux abonnements et aux écritures, pas à un
  abonnement déjà accordé.
- Chaque abonnement et chaque envoi relisent le compte et résolvent les permissions (quelques
  lectures en base) : négligeable au volume du pilote (400 usagers).
- Détournement de WebSocket inter-sites (CSWSH) : l'authentification par témoin ambiant le rend
  possible en principe; il est fermé par la vérification d'origine de la poignée de main
  (même origine, ou origines déclarées `telesoin.tempsreel.origines`), éprouvée par
  `OrigineDeLaPoigneeDeMainTest`. Cette vérification devient donc une garde de sécurité, non un
  simple réglage réseau.

## Vérification

- `SecuriteDeLaVoieTempsReelTest` (unitaire) : provenance de l'identité, session prioritaire,
  compte relu, destinations refusées par défaut, envoi direct au courtier refusé.
- `SuivreUnDossierEnDirectTest` (application) : établissement, titre d'accès, usager lui-même.
- `VoieTempsReelAuthentifieeSurPostgresTest` (vraie connexion WebSocket, PostgreSQL réel, en-têtes de
  développement éteints) : poignée de main sans session refusée; identité de la session malgré une
  trame CONNECT usurpée; dossier d'un autre établissement refusé; envoi direct au courtier refusé;
  compte détruit refusé à la trame suivante puis à la poignée de main; destinations hors liste
  refusées.
- `MessagerieTempsReelTest` (profil de développement) : en-têtes admis sur la poignée de main sans
  session; une session ouverte l'emporte sur eux.
