# ADR-0238 — Signal individuel des messages et des appels : file `/user/queue/signaux`, règle « l'autre côté lit », refus d'un appel

- **Statut** : Accepté
- **Date** : 2026-12-12
- **Story** : US-633 (demande du 2026-12-11 : « appel et messagerie entre usager (sur une application mobile) et
  infirmière sur application web »)
- **S'appuie sur** : ADR-0022 (voie temps réel, identité tirée de la session, revalidation de chaque diffusion),
  ADR-0095 (file individuelle `/user/queue/notifications`), ADR-0236 (compteurs justes à chaque geste; son option 4,
  « un canal par personne », était restée ouverte), ADR-0004 (attributs sémantiques des référentiels)
- **Migrations** : aucune

## Contexte et problème

Les cas e2e d'US-633 (`telesoin-ui/e2e/scenarios/appel-et-messagerie-usager-infirmiere.cas.md`) ont mis au jour ces
défauts :

1. **D1** : un message envoyé par HTTP n'était jamais diffusé au fil du dossier (`/topic/usagers/{id}/messages`). Le
   téléphone et le poste passent tous deux par HTTP. Le fil ouvert de l'infirmière ne bougeait donc pas.
2. **D2** : les sujets STOMP sont **par dossier**, et seul l'écran du dossier ouvert s'y abonne. Hors de ce dossier :
   - la pastille « Messages » du poste ne montait qu'au relevé de la minute;
   - le téléphone ne relevait qu'aux trente secondes;
   - un appel ouvert par l'usager ne sonnait **nulle part**.
3. **D3** : fin, annulation et sortie n'étaient pas annoncées. Le téléphone sonnait encore après l'annulation, et
   l'appelante restait seule dans la salle.
4. **D4** : le correspondant ne pouvait pas refuser un appel; il ne pouvait que le laisser sonner jusqu'à « manqué ».
5. **D5** : terminer, annuler ou quitter ne vérifiaient que l'établissement, pas la portée du dossier.
6. **D6** : le drapeau « lu » d'un message est unique. L'auteur, une collègue ou le proche le levaient pour
   « l'autre côté », d'où :
   - de faux accusés de lecture;
   - une pastille de l'équipe effacée sans qu'aucune infirmière ait lu le message;
   - un compte de l'équipe qui incluait les messages des collègues.
7. **D7** : « Raccrocher » pendant la sonnerie demandait de *terminer* un appel ouvert, une transition interdite.
   - Le refus était tu par l'écran, et l'appel restait ouvert.
   - Le téléphone sonnait encore deux minutes, puis l'appel comptait « manqué ».

## Options considérées

1. **Un sujet par établissement, filtré par le client.** Rejetée : chaque poste recevrait l'existence de messages et
   d'appels de dossiers qu'il ne suit pas. C'est une fuite, même sans contenu.
2. **Calculer les destinataires par l'appartenance à l'équipe du dossier (requête au moment de l'écriture).**
   Rejetée :
   - elle doublerait la règle de portée (`PorteeDuDossier`), et les deux finiraient par diverger;
   - elle ignorerait les proches consentis et les rôles personnalisés.
3. **La notification poussée du téléphone seule (Expo).** Rejetée pour cette story : elle ne couvre pas le poste web,
   et le jeton de l'usager n'est pas encore inscrit (seul l'intervenant l'est, ADR-0095).
4. **Garder le relevé périodique.** Rejetée : un appel qui sonne trente secondes après avoir été lancé est un appel
   manqué.
5. **Un signal par personne connectée, décidé par la règle d'abonnement existante (retenue).** Le serveur parcourt les
   **personnes connectées** à la voie temps réel (`ConnexionsTempsReel.personnesConnectees()`). Pour chacune, il
   rejoue la décision d'abonnement au dossier (`SuivreUnDossierEnDirect.exigerLAbonnement`, la même que pour
   `/topic/usagers/{id}`).
   - Si elle passe, il lui envoie `convertAndSendToUser(…, "/queue/signaux", Signal)`.
   - `Signal` = `{nature: MESSAGE | LECTURE | APPEL, usager, appel}`. Il ne porte jamais le contenu d'un message.
   - Une personne que la règle refuse ne reçoit rien.

## Décision

- **Signaux** : `SignauxPersonnels` (infrastructure).
  - `messageEcrit` est appelé par `AnnoncesDeLaMessagerie`, après la diffusion au fil (correctif de D1).
  - `messageLu` signale une lecture consignée.
  - `appel` est appelé à chaque geste d'appel (ouverture, entrée, sortie, fin, annulation, refus), en même temps que la
    diffusion au sujet du dossier (correctif de D3).
- **Abonnement** : `/user/**` est admis par `AutorisationDesDestinations`; `RevalidationDesDiffusions` revalide
  chaque envoi.
- **Règle « l'autre côté lit »** (D6) : l'usager et son proche écrivent d'un côté, l'équipe (milieu de vie compris) de
  l'autre.
  - `Message.seLitDuCoteDe(lecteur)` décide.
  - `EchangerDesMessages.marquerLu` ignore une lecture du même côté et rend la lecture consignée, à signaler.
  - Le compte des non-lus (`resumerLesFils`, double en mémoire) ne retient que l'autre côté.
  - Le poste et le téléphone n'offrent « Marquer comme lu » et l'accusé (« Lu » / « Envoyé — pas encore lu ») que
    selon cette règle.
- **Refus** (D4) : l'état terminal `REFUSE` (« Refusé » / « Declined »), atteignable depuis `OUVERT` seulement.
  - `SessionAppel.refuser(correspondant)` est refusé à l'appelant lui-même.
  - Point d'entrée : `POST /api/appels/{id}/refus` (204), journalisé `TERMINER_APPEL`.
- **Portée** (D5) : chaque geste sur un appel repose `PARTICIPER_A_UN_APPEL` sur le dossier.
- **Raccrocher** (D7) : `SessionAppel.raccrocher` annule l'appel qui sonne et termine la conversation engagée.
  `PasserUnAppel.terminer` s'y appuie.
- **Clients** :
  - Poste : `VoiePersonnelle` (racine Angular), ouverte avec le relevé de la messagerie. Une arrivée relit le compte.
  - Usager qui appelle son équipe : avis « Un usager appelle son équipe », lien vers l'onglet du dossier où l'appel se
    rejoint.
  - Appel clos par l'autre côté : la salle se quitte, et l'écran le dit.
  - Téléphone : client STOMP minimal (`src/local/voie-personnelle.ts`). Un signal déclenche le relevé existant et
    relit le fil.
  - Sonnerie du téléphone : « Refuser » partout; « Répondre » dans le rendu web (LiveKit), et l'application installée
    renvoie encore au poste.
  - « Appeler mon équipe » ouvre la première nature que l'attribut `reserveeALEquipe=false` ouvre à l'usager.

## Conséquences

- Un message, une lecture ou un appel paraît en quelques secondes chez chaque personne qui suit le dossier, sur le
  poste comme sur le téléphone, sans écran du dossier ouvert. Les cas e2e AM-M1 à M12 et AM-A1 à A13 le vérifient
  (10 scénarios réussis), en exigeant moins de cinq secondes.
- Le relevé périodique demeure le **filet** : la voie coupée se reprend après un délai qui double jusqu'à une minute,
  sur le poste comme sur le téléphone.
- **Limite multi-instance** : chaque instance ne signale que les personnes connectées **chez elle**
  (`ConnexionsTempsReel` est un registre local). Derrière plusieurs instances sans courtier partagé, une personne
  connectée ailleurs l'apprend au relevé suivant. Un courtier relais (STOMP broker relay) lèverait la limite, comme
  pour les sujets par dossier.
- Coût : à chaque écriture, une décision d'abonnement par personne connectée de l'établissement. Elle est faite en
  mémoire, sauf la lecture de portée, déjà mise en cache par requête.
- Le poste ouvre une connexion STOMP de plus (la voie individuelle), à côté de celle du dossier et de celle des
  notifications poussées (ADR-0095). Les réunir en une seule voie est une simplification possible, hors de cette
  story.
- Ce qui reste :
  - le média natif du téléphone (module WebRTC de LiveKit dans un client de développement Expo);
  - la notification poussée de l'usager (sonnerie téléphone verrouillé);
  - un écran d'historique des appels du dossier sur le poste (`GET /api/appels/usagers/{id}` n'est lu que par l'API);
  - la passe filmée sur OVH (US-628).
