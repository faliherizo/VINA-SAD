# ADR-0095 — Pousser les avis de la planification par une boîte d'envoi transactionnelle et des canaux configurables

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigences** : Devis **6.5** (réaffectation rapide : l'intervenant touché en est avisé), **6.7** (interventions
  impossibles à planifier signalées aux responsables)
- **Story** : US-446 (dépendance externe E-16)
- **S'appuie sur** : ADR-0069 (avis d'affectation), ADR-0072 (anomalies de planification), ADR-0022 (voie temps réel
  STOMP), ADR-0049 (verrou des tâches planifiées), ADR-0090 (sécurité au niveau des lignes)
- **Migration** : Liquibase 136

## Contexte et problème

Les avis d'affectation (ADR-0069) ne se lisaient qu'à l'agenda, et les anomalies de planification (ADR-0072) qu'à
l'écran des routes : un intervenant sur la route ou un répartiteur occupé ailleurs ne les voyait qu'en allant les
chercher. Les deux ADR reportaient la notification poussée faute de canal décidé (E-16). Il faut pousser, sans perdre
un avis si la passerelle tombe, sans en envoyer deux fois, et sans faire sortir de renseignement de santé par une
passerelle tierce (APNs, FCM) ni sur un écran verrouillé.

## Options considérées

1. **Boîte d'envoi transactionnelle (outbox) + relais planifié + canaux derrière un port, choisis par paramètre de
   l'établissement; texte fixé par le sujet** (retenue).
2. Appeler la passerelle directement dans le cas d'utilisation : écartée — un appel réseau dans la transaction la
   rallonge et la fait échouer quand la passerelle tombe; hors transaction, un avis écrit peut ne jamais partir, ou
   une notification partir pour un changement annulé.
3. Réutiliser la `PasserelleDEnvoi` du module « communication » (courriel, SMS aux usagers, ADR des rappels) :
   écartée — elle s'adresse à un usager (identifiant d'usager obligatoire), n'a ni reprise ni journal des tentatives,
   et la planification ne requiert pas ce module.
4. Courtier de messages externe (RabbitMQ, Kafka) : écartée pour le pilote — une dépendance d'exploitation de plus;
   la table et le verrou ShedLock suffisent au volume (quelques centaines d'avis par jour).
5. Notifications Web Push (VAPID) pour le répartiteur : reportée — la voie STOMP existe déjà et suffit tant que
   l'écran est ouvert; la zone relit les notifications livrées à l'ouverture.
6. APNs et FCM HTTP v1 en direct : reportée — exige de tenir les clés APNs et le compte de service FCM dans la
   plateforme; Expo Push les tient pour l'application Expo et parle aux deux. Un adaptateur direct s'ajouterait
   derrière le même port, sans toucher au code métier.

## Décision

Option 1.

- **Domaine** (`D/notification/`) : `SujetDeNotification` fixe titre, corps et écran à ouvrir — « Votre tournée a
  changé » (6.5, `/agenda`), « Une intervention reste à planifier » (6.7, `/routes`) — sans nom, lieu ni heure;
  aucune signature n'admet de texte libre (minimisation par le type). `NotificationPoussee` (destinataire, sujet,
  canal, clé d'idempotence), `EnvoiDeNotification` (état EN_ATTENTE → LIVREE | ABANDONNEE), `PolitiqueDeReprise`
  (30 s, doublé, plafond 1 h, 8 tentatives), `ResultatDeLivraison` (livrée, échec temporaire, échec définitif),
  `TentativeDeLivraison` (journal). Ports : `CanalDeNotification`, `BoiteDEnvoi`, `NotificationsRecues`,
  `DepotJetonsDAppareil`, `PreferencesDeDiffusion`. Contexte rattaché au module socle « plateforme ».
- **Application** : `EmettreDesNotifications` dépose, dans la transaction du changement, une notification par
  destinataire et par canal retenu; `AppliquerLePlanDeRoutes` l'appelle pour chaque intervenant avisé (6.5),
  `PlanifierLesRoutes` pour l'auteur et les membres de l'équipe qui la planifient quand une version laisse des
  interventions hors des routes (6.7) — l'écriture du plan et le dépôt partagent une transaction
  (`EcritureNotifiee`). `LivrerLesNotifications` (relais) livre les envois dus, consigne chaque tentative, reprend
  les échecs temporaires, abandonne en le disant un canal absent de l'environnement; une exception d'adaptateur est
  un échec temporaire. `ConsulterMesNotifications`, `EnregistrerMonAppareil` : réservés au personnel.
  `PreferencesDeDiffusionDeLEtablissement` lit les paramètres `notification<Sujet><Canal>` du module « plateforme »
  (booléens déclarés par sujet × canal; défauts : tournée → application et mobile, anomalie → application).
- **Infrastructure** : tables `envoi_de_notification` (unicité établissement + clé + canal : dépôt idempotent),
  `livraison_de_notification` (journal en ajout seul), `jeton_d_appareil`, toutes cloisonnées
  (`telesoin_cloisonner`). `CanalDansLApplication` : file STOMP individuelle `/user/queue/notifications`.
  `CanalExpoPush` : `POST /--/api/v2/push/send`, un message par appareil (`to`, `title`, `body`, `data.sujet`,
  `data.lien`); `DeviceNotRegistered` retire le jeton (définitif), 429, 5xx, `MessageRateExceeded`, réponse
  incomplète ou passerelle injoignable se reprennent, autre refus définitif; jeton d'accès facultatif en en-tête.
  Offert seulement si `telesoin.notifications.expo.adresse` est fixé (choix par environnement). Relais
  `OrdonnanceurDesNotifications` toutes les 10 s, hors cloisonnement (motif ORDONNANCEUR), sous verrou ShedLock.
  `GET /api/notifications`, `PUT /api/notifications/appareils` (OpenAPI engendrée des contrôleurs).
- **Interfaces** : web — zone « Notifications » de la coquille (`role="status"`, `aria-live="polite"`; depuis ADR-0268, une
  cloche de la barre et son panneau déroulant), active pour
  qui a l'écran des routes ou l'agenda, relecture à l'ouverture puis voie STOMP, repli silencieux en relecture
  périodique; mobile (Expo) — `expo-notifications` : permission, jeton Expo enregistré après connexion de
  l'intervenant, affichage au premier plan, toucher → onglet « tournée ».

## Conséquences

- Positives : un avis ne se perd pas (déposé avec le changement), ne part pas deux fois (idempotence en base), une
  passerelle saturée n'est pas assaillie (reprise croissante) et chaque tentative est consignée; le contenu ne porte
  aucun renseignement de santé; le canal se choisit sans livraison. Preuves : `NotificationsPousseesTest`, BDD
  US-446, `NotificationsApplicationTest`, `RoutesApplicationTest`, `ContratDuCanalDeNotification` (application et
  Expo), `SimulateurExpoPushTest`, `ContratDeLaBoiteDEnvoi` (mémoire et PostgreSQL), `NotificationsSurPostgresTest`,
  `ApplicationDuPlanSurPostgresTest`, Karma et e2e `notifications-poussees`, essais mobiles.
- Négatives : la passerelle Expo est éprouvée sur **simulateur** seulement — sans projet EAS, clés APNs ni compte
  FCM de l'organisme, aucune notification n'atteint un vrai appareil; les reçus Expo (`getReceipts`, livraison
  effective à l'appareil) ne sont pas relus. Le courtier STOMP est en mémoire : avec plusieurs instances, la
  notification en direct n'atteint que les écrans de l'instance du relais (les autres la relisent à l'ouverture ou
  à la relecture périodique). Les anomalies sont poussées au calcul d'un plan, non par une veille périodique de
  l'agenda (une intervention devenue non assignée hors plan reste à relever à l'écran, ADR-0072). **Suite** : la
  veille périodique de l'agenda et la relecture des reçus Expo sont décidées par l'ADR-0109.

## Décisions à faire valider

1. Le canal mobile retenu (Expo Push avec les identifiants APNs/FCM de l'organisme, ou APNs/FCM en direct) et le
   compte qui les détient.
2. Les défauts par sujet et par canal, et la durée de conservation du journal des livraisons.
3. Le texte des notifications (validé ici sans renseignement de santé).
