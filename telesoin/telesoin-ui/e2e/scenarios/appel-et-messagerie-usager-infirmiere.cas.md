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
- **Média** : LiveKit réel (`livekit/livekit-server:v1.9 --dev`, conteneur local démarré par le scénario s'il est
  absent), caméra et micro simulés par Chromium (`--use-fake-device-for-media-stream`, `--use-fake-ui-for-media-stream`).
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
| AM-M2 | infirmière web | elle est sur l'accueil, « Messages : aucun non lu. » | l'usager écrit depuis le téléphone | en moins de cinq secondes (et non à la minute), l'accès devient « Messages : 1 non lu. », annoncé dans la région `role="status"` | `MessagerieTempsReelTest` (signal individuel), `voie-personnelle.spec.ts` |
| AM-M3 | infirmière web | « Messages : 1 non lu. » | elle ouvre `/messagerie` puis le fil | le message est lu de lui-même; « Messages : aucun non lu. » sans recharger | US-632 (CN-M1) |
| AM-M4 | usager mobile | son message vient d'être lu par l'infirmière | — (il regarde son fil) | sous son message, « Lu par votre équipe » remplace « Envoyé — pas encore lu », sans quitter l'écran (accusé de lecture) | `messages-a-lire.test.ts` (accusé), signal « lecture » de `MessagerieTempsReelTest` |
| AM-M5 | infirmière web → usager mobile | l'usager est sur l'accueil du téléphone, onglet « Messages » sans pastille | l'infirmière répond « Je vous appelle dans cinq minutes. » | en moins de cinq secondes, l'onglet devient « Messages, 1 en attente » et l'avis « Votre équipe vous a écrit. » paraît (cible ≥ 44 px) | `voie-personnelle.test.ts` (mobile) |
| AM-M6 | usager mobile | « Messages, 1 en attente » | il touche l'avis | le fil s'ouvre, le message de l'équipe est lu de lui-même, l'onglet redevient « Messages » | US-632 (CM-U1) |
| AM-M7 | infirmière web | elle a répondu (AM-M5), fil ouvert | l'usager ouvre son fil (AM-M6) | sous sa réponse, « Lu » paraît sans recharger (accusé de lecture côté équipe) | `echanges.spec.ts` (Karma) |
| AM-M8 | usager mobile | fil ouvert | l'infirmière écrit pendant que le fil est affiché | le message paraît dans le fil du téléphone sans quitter l'écran, et il est lu aussitôt | `voie-personnelle.test.ts` |
| AM-M9 | usager mobile | réseau coupé | il écrit et touche « Envoyer » | avis « Le réseau ne répond pas… », le texte reste dans le champ; au retour du réseau, « Envoyer » le transmet et l'infirmière le reçoit | e2e seulement (comportement existant) |
| AM-M10 | pièces jointes | fil usager ↔ équipe, web et téléphone | — | aucune commande de pièce jointe n'est offerte dans ce fil (les documents passent par « Mes documents » et le dossier) : rien qui laisserait croire à un envoi qui n'existe pas | e2e (absence vérifiée) |
| AM-M11 | infirmière non liée | une infirmière d'une autre équipe ou d'un autre établissement | elle lit, écrit, ou s'abonne au fil de madame Tremblay | refus 403 (HTTP) et abonnement STOMP refusé; elle ne reçoit **aucun** signal individuel pour ce fil | `MessagerieTempsReelTest`, `SignauxPersonnelsTest` |
| AM-M12 | proche aidant mobile → infirmière web | proche consenti de madame Tremblay | le proche écrit depuis le téléphone | l'infirmière le reçoit comme en AM-M1–M2 (« Proche aidant »); sa réponse fait monter l'onglet du proche; le message de l'usager ne compte pas pour le proche (US-632 #6) | e2e, `SignauxPersonnelsTest` |

## Appel

| Cas | Profil / canal | Situation | Action | Attendu | Épinglé par |
|---|---|---|---|---|---|
| AM-A1 | infirmière web → usager mobile | dossier de madame Tremblay ouvert; usager sur l'accueil du téléphone | l'infirmière choisit « Suivi programmé » et touche « Appel vidéo » | en moins de cinq secondes (et non au relevé de trente secondes), le téléphone sonne : dialogue d'alerte « Votre équipe vous appelle — appel vidéo », « Répondre » et « Refuser » de 44 px au moins | `voie-personnelle.test.ts`, `appel-entrant.test.ts` (mobile) |
| AM-A2 | usager mobile | le téléphone sonne | « Répondre » | l'usager entre dans la salle; côté web, l'état passe à « En cours »; **chacun reçoit la piste de l'autre** (LiveKit réel) | `appel-entrant.test.ts`, `PasserUnAppelTest` |
| AM-A3 | usager mobile | le téléphone sonne | « Refuser » | la sonnerie cesse; côté web, « Votre correspondant a refusé l'appel. » et l'appel se ferme; l'historique du dossier dit « Refusé » | `SessionAppelTest`, `PasserUnAppelTest`, `AppelControllerTest` |
| AM-A4 | usager mobile | le téléphone sonne, personne ne répond | le délai de réponse (deux minutes) passe | la sonnerie cesse d'elle-même; l'appel est « Manqué » à l'historique (balayage), non « Terminé » | `SessionAppelTest` (délai), `appel-entrant.test.ts` |
| AM-A5 | infirmière web | appel en cours | elle touche « Raccrocher » | le téléphone quitte l'appel aussitôt (« L'appel est terminé. »); l'historique dit « Terminé » avec sa durée | `AppelControllerTest` (fin diffusée) |
| AM-A6 | usager mobile | appel en cours | il touche « Raccrocher » | la scène de l'infirmière constate le départ; l'appel se termine; l'historique dit « Terminé » | `PasserUnAppelTest` (dernier sortant) |
| AM-A7 | infirmière web | le téléphone sonne | elle annule avant la réponse | la sonnerie du téléphone cesse aussitôt (et non au relevé suivant); l'historique dit « Annulé » | `AppelControllerTest` (annulation diffusée) |
| AM-A8 | usager mobile | appel en cours | le réseau du téléphone tombe dix secondes puis revient | l'appel se rétablit de lui-même (« Reconnexion… » puis « En cours »), sans nouvel appel | e2e (LiveKit réel) |
| AM-A9 | infirmière web | — | « Appel audio » | le téléphone annonce « appel audio »; une fois répondu, aucune caméra n'est publiée (audio seulement) | `appel-entrant.test.ts` |
| AM-A10 | usager mobile → infirmière web | l'infirmière est sur l'accueil web, aucun dossier ouvert | l'usager touche « Appeler mon équipe » (nature « Demande de l'usager ») | l'écran web de l'infirmière annonce « Tremblay, Louise vous appelle » en moins de cinq secondes, avec un lien vers le dossier, où « Rejoindre » la fait entrer dans l'appel | `MessagerieTempsReelTest` (signal d'appel), `voie-personnelle.spec.ts`, `appel-entrant.test.ts` |
| AM-A11 | infirmière non liée | un appel sonne au dossier de madame Tremblay | elle tente d'y entrer, de le terminer, de l'annuler ou de le refuser | refus 403 à chaque geste; l'appel n'en est pas affecté | `PasserUnAppelTest`, `AppelSurUnDossierNonLieHttpTest` |
| AM-A12 | journal | après AM-A2 à AM-A7 | l'infirmière ouvre l'historique des appels du dossier | chaque appel y figure avec sa nature, son état (Terminé, Refusé, Manqué, Annulé), sa durée s'il a eu lieu, et « Non enregistré »; le journal d'utilisation porte l'ouverture, l'entrée, le refus et la fin | `JournalUtilisationTest`, `PasserUnAppelTest` |
| AM-A13 | proche aidant mobile | proche consenti, sur l'accueil du téléphone | l'infirmière appelle le dossier de madame Tremblay | le téléphone du proche sonne aussi; il peut répondre (même salle) | `SignauxPersonnelsTest` |

## Ce qui reste hors de ces scénarios

- **Appareil réel** : les flux Maestro 13 et 14 sont écrits; ils exigent un émulateur et un serveur joignable. Le média
  sur l'application **native** (iOS, Android) demande le module WebRTC de LiveKit dans un client de développement Expo :
  sur l'appareil, « Répondre » ouvre l'appel dans le navigateur du téléphone (même compte), le rendu web de l'application
  le tient en place.
- **OVH filmé** : à rejouer par la campagne US-628, après intégration.
