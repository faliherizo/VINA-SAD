# Cas e2e — Appel et messagerie entre l'usager (application mobile) et l'infirmière (application web) (US-633)

- **Exigence** : demande du 2026-12-11 — « appel et messagerie entre usager (sur une application mobile) et infirmière
  sur application web »; critères 10.x du Devis (messagerie sécurisée, appels audio et vidéo, journalisation au
  dossier). Antécédent : US-632 (compteurs justes à chaque geste, ADR-0236).
- **Deux canaux dans le même scénario** : l'infirmière dans l'application web (Angular, `/messagerie`, dossier de
  l'usager), l'usager ou son proche dans l'application mobile, par son rendu web (export Expo `dist-web`) dans un
  second contexte de navigateur, à la taille d'un téléphone (390 × 844). Spécification :
  `e2e/appel-et-messagerie/appel-et-messagerie-usager-infirmiere.spec.ts`, configuration
  `playwright.appel-et-messagerie.config.ts` (les deux serveurs). Appareil réel : flux Maestro
  `telesoin-mobile/.maestro/13-messagerie-avec-l-infirmiere.yaml` et `14-appel-de-l-infirmiere.yaml`.
- **Données** : `e2e/donnees/appel-et-messagerie-usager-infirmiere.json`. Un **seul serveur simulé**, partagé par les deux
  contextes, tient l'état (messages et drapeau « lu », appels et leur état) et se comporte comme le serveur réel :
  chaque écriture publie ce que le serveur publie — le fil du dossier (`/topic/usagers/{id}/messages|appels`) et le
  **signal individuel** de chaque personne concernée (`/user/queue/signaux`, ADR-0238). Ce que le simulateur publie
  est épinglé côté serveur par `MessagerieTempsReelTest` (vraie connexion WebSocket) : le simulateur ne peut pas
  promettre ce que le serveur ne fait pas.
- **Média** : LiveKit réel (`livekit/livekit-server:v1.9 --dev`, conteneur local `us633-livekit` lancé avant la
  passe : `docker run -d --rm --name us633-livekit -p 7880:7880 -p 7881:7881 -p 7882:7882/udp
  livekit/livekit-server:v1.9 --dev --bind 0.0.0.0 --node-ip 127.0.0.1`), caméra et micro simulés par Chromium (`--use-fake-device-for-media-stream`, `--use-fake-ui-for-media-stream`).
  Le jeton remis par le serveur simulé est signé avec la clé de développement de LiveKit : la salle, la
  négociation ICE et les pistes sont réelles. Sans conteneur joignable, les cas média sont **sautés, jamais réputés
  réussis**.
- **Contrôles à chaque état web et mobile** : axe-core sans violation (WCAG 2.2 AA, SGQRI 008 3.0),
  `verifierAucunDebordement`, `verifierAucunRecouvrementGeneral`; côté usager (grand public, population âgée), les
  commandes de l'appel et de la messagerie mesurent **au moins 44 × 44 px**.
- **Hors e2e, à leur couche** : chaque correctif garde son essai unitaire ou d'intégration (colonne « Épinglé par »).

## Messagerie

| Cas | Profil / canal | Situation | Action | Attendu | Épinglé par |
|---|---|---|---|---|---|
| AM-M1 | usager mobile → infirmière web | l'infirmière a le fil de madame Tremblay ouvert dans `/messagerie` | l'usager écrit « J'ai le souffle court ce matin. » et touche « Envoyer » | le champ se vide; sans recharger ni attendre, le message paraît dans le fil web de l'infirmière, signé « Usager » | `CommunicationControllerTest`, `MessagerieTempsReelTest` (un message envoyé par HTTP est diffusé au fil) |
| AM-M2 | infirmière web | elle est sur l'accueil, accès « Messages » sans pastille | l'usager écrit depuis le téléphone | en moins de cinq secondes (et non à la minute), la pastille de l'accès « Messages » affiche 1, annoncée dans la région `role="status"` | `MessagerieTempsReelTest` (signal individuel), `voie-personnelle.spec.ts` |
| AM-M3 | infirmière web | pastille « Messages » à 1 | elle ouvre `/messagerie` puis le fil | le message est lu de lui-même; « Messages : aucun non lu. » sans recharger | US-632 (CN-M1) |
| AM-M4 | usager mobile | son message vient d'être lu par l'infirmière | — (il regarde son fil) | sous son message, « Lu par votre équipe » remplace « Envoyé — pas encore lu », sans quitter l'écran (accusé de lecture) | `appel-de-l-equipe.test.ts` (accusé, AE-03), signal « lecture » de `MessagerieTempsReelTest` |
| AM-M5 | infirmière web → usager mobile | l'usager est sur l'accueil du téléphone, onglet « Messages » sans pastille | l'infirmière écrit « Avez-vous pris votre diurétique ? » | en moins de cinq secondes, l'onglet devient « Messages, 1 en attente » et l'avis « Votre équipe vous a écrit. » paraît (cible ≥ 44 px) | `voie-personnelle.test.ts` (mobile, VP-02 à VP-04) |
| AM-M6 | usager mobile | « Messages, 1 en attente » | il touche l'avis | le fil s'ouvre, le message de l'équipe est lu de lui-même, l'onglet redevient « Messages » | US-632 (CM-U1) |
| AM-M7 | infirmière web | elle a répondu (AM-M5), fil ouvert | l'usager ouvre son fil (AM-M6) | sous sa réponse, « Lu » paraît sans recharger (accusé de lecture côté équipe) | `echanges.spec.ts` (Karma) |
| AM-M8 | usager mobile | fil ouvert | l'infirmière écrit pendant que le fil est affiché | le message paraît dans le fil du téléphone sans quitter l'écran, et il est lu aussitôt | `voie-personnelle.test.ts` |
| AM-M9 | usager mobile | réseau coupé (l'envoi échoue comme sans connexion : le mode hors ligne du navigateur ne s'applique pas aux requêtes interceptées) | il écrit et touche « Envoyer » | avis « Le réseau ne répond pas… », le texte reste dans le champ; au retour du réseau, « Envoyer » le transmet et l'infirmière le reçoit en direct | e2e seulement (comportement existant) |
| AM-M10 | pièces jointes | fil usager ↔ équipe, web et téléphone | — | aucune commande de pièce jointe n'est offerte dans ce fil (les documents passent par « Mes documents » et le dossier) : rien qui laisserait croire à un envoi qui n'existe pas | e2e (absence vérifiée) |
| AM-M11 | infirmière non liée | une infirmière d'une autre équipe ou d'un autre établissement | elle lit, écrit, ou s'abonne au fil de madame Tremblay | refus 403 (HTTP) et abonnement STOMP refusé; elle ne reçoit **aucun** signal individuel pour ce fil | **hors e2e** — décidé par le serveur, que le simulateur ne ferait que recopier : `MessagerieTempsReelTest` (`signalIndividuelDuMessage`, SQ-AT ne reçoit rien), `SignauxPersonnelsTest` |
| AM-M12 | proche aidant mobile → infirmière web | proche consenti de madame Tremblay | le proche écrit depuis le téléphone | l'infirmière le reçoit comme en AM-M1–M2 (« Proche aidant »); sa réponse fait monter l'onglet du proche; le message de l'usager ne compte pas pour le proche (US-632 #6) | e2e, `SignauxPersonnelsTest` |

## Appel

| Cas | Profil / canal | Situation | Action | Attendu | Épinglé par |
|---|---|---|---|---|---|
| AM-A1 | infirmière web → usager mobile | dossier de madame Tremblay ouvert (« Notes et formulaires », bloc des échanges); usager sur l'accueil du téléphone | l'infirmière choisit « Suivi programmé » et touche « Appel vidéo » | en moins de cinq secondes (et non au relevé de trente secondes), le téléphone sonne : bannière d'alerte « Votre équipe vous appelle en vidéo », « Répondre » et « Refuser » de 56 px de haut. Sur l'application installée, « Refuser » seul, et la bannière dit de répondre depuis la tablette ou l'ordinateur | `voie-personnelle.test.ts`, `appel-de-l-equipe.test.ts` (AE-01, AE-02) |
| AM-A2 | usager mobile | le téléphone sonne | « Répondre » | l'usager entre dans la salle « Appel avec votre équipe »; côté web, l'état passe à « En cours »; **chacun reçoit la piste de l'autre** (LiveKit réel) | `PasserUnAppelTest` |
| AM-A3 | usager mobile | le téléphone sonne | « Refuser » | la sonnerie cesse; côté web, « Votre correspondant a refusé l'appel. » et l'appel se ferme; l'appel est « Refusé » | `SessionAppelTest` (AppelsRefuses), `PasserUnAppelTest` (refus), `MessagerieTempsReelTest` (signalDAppelEtRefus), `service-appels.spec.ts` |
| AM-A4 | usager mobile | le téléphone sonne, personne ne répond | le délai de réponse (deux minutes) passe | la sonnerie cesse d'elle-même; l'appel est « Manqué » à l'historique (balayage), non « Terminé » | **hors e2e** (deux minutes d'attente) : `SessionAppelTest` (délai), `PasserUnAppelTest` (Balayages) |
| AM-A5 | infirmière web | appel en cours | elle touche « Raccrocher » | la salle du téléphone se ferme d'elle-même (le départ de l'infirmière est constaté par le serveur média); l'appel est « Terminé » | `AppelEtMessagerieControllersTest` (fin diffusée) |
| AM-A6 | usager mobile | appel en cours | il touche « Raccrocher » | côté web, « L'appel est terminé. » et la salle se ferme; l'appel est « Terminé » | `PasserUnAppelTest` (cloturesRendentLaVue), `service-appels.spec.ts` |
| AM-A7 | infirmière web | le téléphone sonne | elle touche « Raccrocher » avant la réponse | la sonnerie du téléphone cesse aussitôt (et non au relevé suivant); l'appel est « Annulé » (et non resté ouvert : défaut D7) | `SessionAppelTest` (raccrocherSelonLEtat), `PasserUnAppelTest` (raccrocherPendantLaSonnerie) |
| AM-A8 | usager mobile | appel en cours | la liaison avec le serveur média tombe (conteneur gelé par `docker pause`) puis revient | l'appel se rétablit de lui-même (« Reconnexion… » puis « Appel en cours »), sans nouvel appel | e2e (LiveKit réel) |
| AM-A9 | infirmière web | — | « Appel audio » | le téléphone annonce « Votre équipe vous appelle », sans « vidéo »; une fois répondu, aucune caméra n'est publiée (audio seulement) | e2e (dans AM-A3), `SalleDAppel.web.tsx` |
| AM-A10 | usager mobile → infirmière web | l'infirmière est sur l'accueil web, aucun dossier ouvert | l'usager touche « Appeler mon équipe » dans « Messages » (nature lue sur l'attribut `reserveeALEquipe=false`, « Demande de l'usager ») | l'écran web de l'infirmière annonce « Un usager appelle son équipe » en moins de cinq secondes (sans nom : l'avis est minimisé), avec le lien « Ouvrir le dossier pour répondre » vers `/usagers/{id}/notes-et-formulaires`, où « Rejoindre » la fait entrer dans l'appel | `MessagerieTempsReelTest` (signalDAppelEtRefus), `service-messagerie.spec.ts`, `appel-de-l-equipe.test.ts` (AE-04) |
| AM-A11 | infirmière non liée | un appel sonne au dossier de madame Tremblay | elle tente d'y entrer, de le terminer, de l'annuler ou de le refuser | refus 403 à chaque geste; l'appel n'en est pas affecté | **hors e2e** (décision du serveur) : `PasserUnAppelTest` (gestesHorsPortee) |
| AM-A12 | journal | après AM-A2 à AM-A7 | — | l'état final de chaque appel (Terminé, Refusé, Annulé) et la suite des gestes reçus par le serveur (ouverture, entrée, fin / refus) sont vérifiés à la fin de chaque cas; l'historique se lit par `GET /api/appels/usagers/{id}` — **aucun écran web ne l'affiche encore** (écart signalé, hors US-633) | `JournalUtilisationTest`, `PasserUnAppelTest` (HistoriqueEtCompteurs) |
| AM-A13 | proche aidant mobile | proche consenti, sur l'accueil du téléphone | l'infirmière appelle le dossier de madame Tremblay | le téléphone du proche sonne aussi; il répond, et l'appel passe « En cours » côté web | `SignauxPersonnelsTest` |

## Résultats

- **2026-12-12, poste local, LiveKit `--dev` réel** : `npx playwright test -c playwright.appel-et-messagerie.config.ts`
  — **10 cas sur 10 réussis** (AM-M1 à M8 et M10 regroupés, M9, M12; A1-A2-A5-A12 regroupés, A3 avec A9, A6, A7, A8,
  A10, A13), axe-core, débordement, recouvrement et cibles (44 px côté téléphone) contrôlés à chaque état.
- Hors e2e, à leur couche : AM-M11, AM-A4, AM-A11 (voir « Épinglé par »).

## Ce qui reste hors de ces scénarios

- **Appareil réel** : les flux Maestro 13 et 14 sont écrits; ils exigent un émulateur et un serveur joignable. Le média
  sur l'application **native** (iOS, Android) demande le module WebRTC de LiveKit dans un client de développement Expo :
  sur l'appareil, la sonnerie offre « Refuser » et dit de répondre depuis la tablette ou l'ordinateur; le rendu web de
  l'application répond en place.
- **OVH filmé** : à rejouer par la campagne US-628, après intégration.
