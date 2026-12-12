# Cas e2e — Compteurs des notifications justes à chaque geste (US-632)

- **Exigence** : demande du 2026-12-11 — « le total doit incrémenter / décrémenter quand on ouvre la tâche, pareil
  pour les messages »; critères 5.x (tâches) et 10.x (messagerie) du Devis. Antécédents : D2 (compteur « Tâches »
  d'équipe) et D4 (ses propres messages comptés non lus) d'US-610.
- **Écrans** : la barre de la coquille (accès « Tâches » et « Messages », leur pastille et leur région annoncée),
  `/taches`, `/messagerie`, `/echanges`; deux onglets de la même personne. Côté téléphone :
  `e2e/mobile-natif/compteurs-des-notifications-mobiles.spec.ts` (cas CM-*), même fichier de données.
- **Données** : `e2e/donnees/compteurs-des-notifications.json`. Le serveur simulé tient l'état, partagé par les onglets
  d'un même scénario : chaque `POST /api/taches/{id}/consultation` retire la tâche du compte « à voir », chaque
  `POST /api/communication/messages/{id}/lecture` lève le drapeau « lu », et les relevés relisent cet état. Une
  « arrivée » est une écriture faite par le scénario au nom d'une autre personne, directement dans cet état.
- **Contrôles à chaque état** : axe-core sans violation (WCAG 2.2 AA, SGQRI 008 3.0), aucun débordement horizontal,
  aucun recouvrement; la pastille est écrite (non seulement colorée) et le compte est publié dans une région
  `role="status"` (WCAG 4.1.3) — pour « Tâches » comme pour « Messages ».

## Inventaire des compteurs

| Compteur | Où | Source | Relevé |
|---|---|---|---|
| Tâches à voir | barre web (pastille + région annoncée), tuile « À voir » de `/taches`, mention « À voir — jamais ouverte » par ligne | `GET /api/taches/compteurs` (`aVoir`), `GET /api/taches` (`aVoir` par ligne) | ouverture, puis chaque minute; aussitôt après une ouverture, un geste, ou un signal d'un autre onglet; au retour sur l'onglet |
| Messages non lus (usager) | barre web « Messages », liste `/messagerie` | `GET /api/communication/mes-conversations` | idem, et à chaque lecture consignée |
| Échanges non lus (intervenants) | barre web « Messages » (réunis), colonne `/echanges` | `GET /api/echanges` (`nonLus`) | idem; l'écran des échanges y verse ce qu'il lit |
| Tâches (intervenante, téléphone) | « Ma journée » → « Tâches » (« n à voir · n ouvertes · n en retard »), mention par carte | `GET /api/taches?assigneA=…` (`aVoir`) | à l'ouverture de l'écran; aussitôt à l'ouverture d'une tâche |
| Messages (usager, proche, téléphone) | onglet « Messages, n en attente », accueil « n nouveaux messages » | `GET /api/communication/…/messages` | trente secondes; aussitôt après une lecture |

## Cas

| Cas | Profil | Situation | Action | Attendu |
|---|---|---|---|---|
| CN-T1 | intervenante | deux tâches à voir, une déjà vue | ouvrir `/taches` | l'accès se nomme « Tâches : 2 tâches à voir. », porte « 2 » écrit; la tuile « À voir » vaut 2; deux lignes portent « À voir — jamais ouverte » |
| CN-T2 | intervenante | idem | ouvrir l'historique d'une tâche à voir | la consultation part une fois; sans recharger, l'accès devient « Tâches : 1 tâche à voir. », la tuile 1, la ligne perd sa mention; rouvrir la même tâche n'envoie rien de plus |
| CN-T3 | intervenante | une tâche à voir | ouvrir l'historique d'une tâche déjà vue | aucune consultation n'est envoyée; le compte ne bouge pas |
| CN-T4 | intervenante | une tâche à voir, sur l'accueil | une autre personne lui confie une tâche; une minute passe | sans recharger, l'accès devient « Tâches : 2 tâches à voir. » |
| CN-T5 | intervenante | deux onglets ouverts, deux tâches à voir | ouvrir une tâche dans l'onglet A | l'onglet B, sans recharger ni attendre la minute, passe à « Tâches : 1 tâche à voir. » |
| CN-T6 | intervenante | deux tâches à voir | changer de filtre (« Toutes », « En retard seulement »), changer de page | le compte de la barre ne bouge pas |
| CN-T7 | intervenante | une tâche à voir | créer elle-même une tâche | sa propre tâche n'est pas « à voir » : le compte reste à 1 |
| CN-T8 | pilote | deux tâches à voir pour lui | ouvrir une tâche | sa pastille tombe à 1 (elle est la sienne, non celle de l'équipe) |
| CN-M1 | intervenante | un message reçu non lu, un message d'elle-même | ouvrir `/messagerie` puis le fil | « Messages : 1 non lu. » puis « aucun non lu. » sans recharger; son propre message n'est jamais compté ni marqué |
| CN-M2 | intervenante | aucun non lu, sur l'accueil | l'usager écrit; une minute passe | sans recharger, « Messages : 1 non lu. » |
| CN-M3 | intervenante | un message reçu non lu, deux onglets | lire le fil dans l'onglet A | l'onglet B passe à « Messages : aucun non lu. » sans recharger ni attendre la minute |
| CN-M4 | intervenante | onglet en arrière-plan, un non lu | le message est lu ailleurs (autre appareil), puis elle revient sur l'onglet | au retour (`visibilitychange`), « Messages : aucun non lu. » |
| CN-E1 | intervenante | échanges : deux non lus dans « SAD Est » | ouvrir la discussion | « Messages : 2 non lus. » devient « aucun non lu. » sans recharger |

## Téléphone (rendu web d'Expo, `mobile-natif`)

| Cas | Profil | Situation | Action | Attendu |
|---|---|---|---|---|
| CM-I1 | intervenante | « Ma journée » : deux tâches à voir sur trois | ouvrir « Mes tâches », ouvrir une tâche à voir | la consultation part; la carte perd « À voir — jamais ouverte »; de retour sur « Ma journée », « 1 à voir · 3 ouvertes » |
| CM-U1 | usager | deux messages de l'équipe non lus, un d'elle-même | ouvrir l'onglet « Messages » | les deux messages de l'équipe sont lus d'eux-mêmes, le sien jamais; l'onglet passe de « Messages, 2 en attente » à « Messages » sans attendre le relevé de trente secondes |
| CM-P1 | proche | un message de l'équipe non lu, un message de l'usager non lu | ouvrir « Messages » | seul celui de l'équipe est lu et compté : le message de l'usager, adressé à l'équipe, reste non lu pour elle |
