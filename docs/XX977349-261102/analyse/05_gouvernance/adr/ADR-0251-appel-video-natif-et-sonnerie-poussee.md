# ADR-0251 — Appel vidéo natif de l'usager sur téléphone : LiveKit natif, sonnerie poussée directe (PushKit/CallKit, FCM haute priorité) sans contenu clinique

- **Statut** : Accepté le 2026-12-13 (mise en œuvre par US-634)
- **Date** : 2026-12-13
- **Story** : US-634 (ligne 26 quinquies de `03_roadmap_stories/05_stories_restantes.md`), constat d'US-633
- **Exigences** : critères 7.x (application mobile de l'usager) et 18.x (accessibilité) du Devis; section 10.6 de
  l'avis (appels audio et vidéo); WCAG 2.2 AA / SGQRI 008 3.0 sur mobile; loi 25 (minimisation)
- **S'appuie sur** : ADR-0048 (relais TURN sur 443/TLS), ADR-0090 et ADR-0223 (cloisonnement), ADR-0095 (canal de
  notifications poussées), ADR-0132 (projets natifs engendrés, jamais versionnés), ADR-0238 (signal individuel des
  messages et des appels)
- **Migrations** : Liquibase 390 (PostgreSQL) et 391 (SQL Server), table `appareil_de_sonnerie` cloisonnée
- **Attentes externes** : ⛔ compte Apple Developer de l'organisme (clé APNs `.p8` autorisée VoIP, identifiant
  d'équipe, appareil iOS réel : PushKit ne livre rien à un simulateur); ⛔ projet Firebase de l'organisme
  (`google-services.json` dans la construction Android, compte de service FCM côté API)

## Contexte et problème

US-633 a livré l'appel entre l'infirmière (web) et l'usager. Sur l'application **installée**, deux manques restaient :

1. aucun module média natif : l'usager pouvait refuser un appel, mais devait passer à une tablette ou un ordinateur
   pour répondre;
2. rien ne sonnait application fermée : la voie individuelle (WebSocket, ADR-0238) et le relevé de trente secondes ne
   vivent que tant que l'application est au premier plan.

Questions à trancher : quel média natif; par quelle voie faire sonner un téléphone dont l'application est fermée,
sur iOS et sur Android; que porte la poussée; qui elle atteint; comment l'éprouver sans service externe; comment
demander caméra et micro sans surprendre une personne âgée.

## Options considérées

### Média natif

1. **Ouvrir la salle web dans une WebView.** Écartée : WebRTC dans une WebView iOS exige des réglages fragiles, la
   caméra se perd à chaque mise en arrière-plan, et l'on dupliquerait le rendu web dans un conteneur que ni VoiceOver ni
   TalkBack ne lisent bien.
2. **`react-native-webrtc` seul, signalisation LiveKit réécrite.** Écartée : réécrire un client SFU.
3. **SDK officiel `@livekit/react-native` + `@livekit/react-native-webrtc`, plugins Expo
   `@livekit/react-native-expo-plugin` et `@config-plugins/react-native-webrtc` (retenue).** Le même `livekit-client`
   que le web; le serveur média et les jetons d'US-633 servent tels quels. Exige une construction de développement ou
   de production (`expo prebuild`), pas Expo Go : `peutRepondreIci(plateforme, mediaNatifPresent)` détecte le module
   (`NativeModules.LKRNWebRTCModule`) et, sans lui, la sonnerie renvoie au poste comme avant plutôt que d'ouvrir une salle
   muette.

### Voie de la sonnerie

1. **Garder la seule voie individuelle (WebSocket).** Écartée : rien ne sonne application fermée — le constat même.
2. **Passerelle Expo Push (déjà employée pour les avis, ADR-0095).** Écartée pour la sonnerie : Expo Push ne sait pas
   émettre de poussée VoIP (PushKit); elle ajoute un tiers sur le chemin d'un appel; ses reçus sont différés.
3. **Poussée d'alerte iOS « time-sensitive ».** Écartée : une bannière, pas une sonnerie; elle se perd sous les
   autres avis, et ne réveille pas l'application pour qu'elle relise l'appel.
4. **Bibliothèques communautaires `react-native-callkeep` + `react-native-voip-push-notification`.** Écartée : deux
   modules natifs de plus, maintenus irrégulièrement, avec des plugins Expo tiers; le besoin tient en une centaine de
   lignes Swift.
5. **Appels directs aux services des plateformes (retenue)** : APNs **VoIP** (PushKit) présenté par **CallKit** sur
   iOS, par un module Expo local `modules/sonnerie-voip` (abonné du délégué d'application : PushKit démarre avant tout
   JavaScript, condition d'iOS pour une poussée VoIP application tuée — chaque poussée est présentée à CallKit, même
   illisible, sinon iOS cesse de livrer); **FCM HTTP v1 haute priorité** sur Android (`android.priority=HIGH`, TTL =
   reste du délai de réponse, avis sur le canal « appels » d'importance maximale pour SONNER, données seules pour
   TAIRE), jeton natif obtenu par `expo-notifications` (`getDevicePushTokenAsync`).
   - Plein écran Android (`USE_FULL_SCREEN_INTENT` et `ConnectionService`) **reporté** : depuis Android 14, Google
     Play réserve cette permission aux applications d'appel déclarées comme telles; l'avis prioritaire ouvre
     l'application, dont la bannière fait sonner et répondre.

### Ce que porte la poussée

Elle traverse Apple et Google. Elle ne porte donc **rien de clinique** :
`{"type":"appel","appel":"<uuid opaque>","geste":"SONNER"|"TAIRE","video":"oui"|"non","expireA":"<ISO-8601>"}`.
Ni nom, ni nature, ni identifiant d'usager; l'écran CallKit affiche « Votre équipe de soins ». À la réception,
l'application relit `GET /api/appels/usagers/{id}/ouverts` sous sa session : la poussée **déclenche** la relecture,
elle ne la remplace pas (même principe que le signal individuel, ADR-0238). Côté mobile, la lecture est stricte
(`lireLeSignal`) : une poussée d'un autre sujet ou mal formée ne fait jamais sonner.

Geste : **SONNER** quand l'appel est `OUVERT`; **TAIRE** pour tout autre état (en cours — répondu ailleurs —,
terminé, annulé, refusé, manqué). Échéance : ouverture + `SessionAppel.DELAI_DE_REPONSE` (APNs `apns-expiration`,
FCM `ttl`) : un téléphone rallumé une heure plus tard ne sonne pas pour un appel éteint.

### Qui la reçoit

1. **Tous les appareils inscrits au dossier.** Écartée : un proche dont le consentement est révoqué continuerait de
   sonner.
2. **Appareils inscrits au dossier, sauf ceux de l'appelant, et seulement si, à l'instant de la sonnerie, leur
   titulaire est l'usager lui-même ou un tiers au consentement actif de consultation (retenue).** Le consentement est
   relu à chaque sonnerie (`RegleDeSonnerie`) : une révocation prend effet à l'appel suivant. L'inscription
   (`PUT /api/appels/appareils-de-sonnerie`) est réservée au côté domicile (usager, proche, milieu de vie) qui peut
   participer à un appel du dossier; le retrait (`POST …/retrait`) ne touche qu'un jeton de la personne connectée et
   se fait à la déconnexion, pour qu'un téléphone prêté ne sonne plus pour la personne précédente.

### Persistance et exécution

- **Clé de la table : empreinte SHA-256 du jeton, non le jeton.** Un jeton FCM peut atteindre 4 096 caractères;
  SQL Server borne une clé d'index à 900 octets. Le jeton est gardé à côté; son texte journalisé ne montre que ses
  huit derniers caractères.
- **Asynchrone, effet de bord jamais condition.** La sonnerie part sur un exécuteur borné, sous la portée de
  l'établissement (`CloisonnementDeLaBase.restreindreA`), après le geste d'appel; un service de poussée lent ou en
  panne ne retarde ni ne fait échouer l'ouverture de l'appel. Un jeton que le service dit périmé est retiré.
- **Ports et adaptateurs.** Domaine `communication.sonnerie` sans dépendance (`VoieDeSonnerie`, `JetonDeSonnerie`,
  `SignalDeSonnerie`, `IssueDeSonnerie`, ports `DepotAppareilsDeSonnerie` et `PasserelleDeSonnerie`); aiguillage par
  voie dans une table construite d'une liste de passerelles (une voie s'ajoute sans toucher au cas d'utilisation).
  Adaptateurs réels `PasserelleApnsVoip` (HTTP/2, JWT ES256 régénéré toutes les 50 minutes) et `PasserelleFcm`
  (OAuth2 jwt-bearer RS256, jeton d'accès en cache); **bac à sable** `PasserelleDeSonnerieSimulee`, par défaut
  (`TELESOIN_SONNERIE_MODE=simulee`). En mode `reelle`, toute clé manquante arrête le démarrage; les clés sont lues
  dans des fichiers nommés par des variables d'environnement (coffre), jamais dans le dépôt.
- **Contrats.** Le contrat de `PasserelleDeSonnerie` est joué contre la doublure et contre chaque adaptateur réel
  face à un simulateur HTTP local fidèle aux contrats publics FCM v1 et APNs (en-têtes, JWT vérifiable, corps, codes);
  le contrat du dépôt sur PostgreSQL et SQL Server réels. Aucun essai n'appelle Apple ni Google.

### Permissions, repli et reconnexion sur le téléphone

- **Expliquer avant de demander.** La salle native affiche d'abord « Avant de répondre » : pourquoi la caméra et le
  micro, et que refuser la caméra laisse l'appel en audio; « Continuer » déclenche seulement alors la demande du
  système. Déjà accordées (Android), l'explication n'est pas relue à chaque appel. Les textes d'usage iOS
  (`NSCameraUsageDescription`, `NSMicrophoneUsageDescription`) disent la même chose.
- **Repli audio.** Caméra refusée, absente ou en panne : l'appel continue en audio, et l'écran le dit; micro refusé :
  l'écran dit que l'équipe n'entendra pas et où l'autoriser.
- **Reconnexion.** Les événements `Reconnecting`/`Reconnected` de LiveKit passent la salle en « Réseau perdu :
  reconnexion… » puis la ramènent où elle en était; une fois l'appel fini, rien ne le rouvre.
- La décision vit dans `local/deroulement-de-l-appel.ts` et `local/sonnerie-poussee.ts`, éprouvés sous Node; les
  composants ne font que l'afficher.

### Écart corrigé en chemin : la voie individuelle muette sur l'application installée

Jouée pour la première fois sur émulateur, la voie d'US-633 (ADR-0238) s'ouvrait sans jamais rien recevoir : React
Native coupe une chaîne au premier octet nul en la passant au module natif, et la trame STOMP `CONNECT` partait sans
sa fin — le serveur l'attendait toujours. L'appel de l'infirmière ne sonnait qu'au relevé de trente secondes. Les
trames montantes partent désormais **en binaire** hors du navigateur (`codageDesTrames`, octet nul compris); le
navigateur garde le texte. Écarté : une bibliothèque STOMP (`@stomp/stompjs` et son option `forceBinaryWSFrames`),
pour trois trames.

### Accessibilité mobile

Cibles d'au moins 56 points (`GrosBouton`, bannière d'appel), au-delà des 44 exigés; phase de l'appel en région vive
lue par VoiceOver et TalkBack; image de l’équipe nommée;
image bornée à la largeur de l'écran en 4:3, sous le titre et au-dessus des boutons, sans recouvrement; couleurs
reprises des jetons du thème, dont le contraste est déjà calculé (ADR-0200).

## Décision

Options retenues ci-dessus : SDK LiveKit officiel natif par plugins Expo; sonnerie directe par APNs VoIP + CallKit
(module Expo local) et FCM v1 haute priorité; poussée sans contenu clinique qui fait relire l'appel sous session;
destinataires relus à chaque sonnerie; table à clé d'empreinte; poussée asynchrone; bac à sable par défaut;
explication avant demande, repli audio et reconnexion annoncés.

## Conséquences

- **Positives** : l'usager répond et raccroche sur son téléphone; le téléphone sonne application fermée (une fois les
  comptes ⛔ fournis); rien de clinique ne quitte la plateforme par la poussée; l'API s'éprouve entièrement sans
  service externe.
- **Négatives** : l'application n'est plus utilisable en Expo Go pour les appels (construction de développement
  requise); deux services externes de plus à exploiter (clés APNs et FCM à renouveler, coffre); permissions caméra et
  micro désormais déclarées sur Android (CAMERA, RECORD_AUDIO, MODIFY_AUDIO_SETTINGS), retirées de la liste bloquée.
- **À suivre** : plein écran Android si l'organisme déclare l'application comme application d'appel; essai sur appareil
  iOS réel avec la clé VoIP de l'organisme; rejouer les parcours Maestro 13 et 14 sur la démonstration OVH après
  déploiement.
