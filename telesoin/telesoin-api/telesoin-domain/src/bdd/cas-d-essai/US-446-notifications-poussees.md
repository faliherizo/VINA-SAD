# Cas d'essai — US-446 : pousser à l'intervenant sa tournée changée, et au répartiteur l'intervention à planifier

- **Exigences** : Devis 6.5 — réaffectation rapide d'une route ou d'interventions (l'intervenant touché en est
  **avisé hors de l'écran de l'agenda**); Devis 6.7 — les interventions impossibles à planifier sont **signalées aux
  responsables**.
- **Objets essayés** : `SujetDeNotification`, `NotificationPoussee`, `EnvoiDeNotification`, `PolitiqueDeReprise`
  (domaine); `EmettreDesNotifications`, `LivrerLesNotifications`, `AppliquerLePlanDeRoutes`, `PlanifierLesRoutes`
  (application) — ADR-0095, Liquibase 136.
- **Fonctionnalités** : `src/bdd/resources/bdd/domaine/notification/notifications-poussees.feature` (domaine).
- **Autres preuves** : `NotificationsPousseesTest`, `NotificationsApplicationTest`, `RoutesApplicationTest`
  (avis et anomalies notifiés), `ContratDuCanalDeNotification` (canal dans l'application, passerelle Expo sur
  simulateur), `ContratDeLaBoiteDEnvoi` (double en mémoire et PostgreSQL), `NotificationsSurPostgresTest`, Karma
  `notifications-poussees.spec.ts`, e2e `notifications-poussees.spec.ts`, essais mobiles
  `notifications-poussees.test.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Une intervention confiée à « inf.a » par le plan de routes | Composer la notification | « Votre tournée a changé » / « Ouvrez Télésoin pour voir vos interventions à jour. », écran `/agenda`; ni nom d'usager, ni lieu, ni heure | Minimisation : aucun renseignement de santé ne traverse la passerelle |
| CE-02 | Une notification déposée dans la boîte d'envoi | Le canal l'accepte | Livrée, close, une ligne au journal des livraisons | Journal des livraisons |
| CE-03 | La passerelle répond « 429 » trois fois | Tenter, attendre, retenter | Reprises à 30 s, puis 1 min, puis 2 min (plafond) | Reprise à délai croissant |
| CE-04 | La passerelle reste saturée | Quatrième tentative (sur 4 permises) | Abandonnée, quatre lignes au journal | Pas de tentative sans fin |
| CE-05 | L'appareil n'est plus enregistré (« DeviceNotRegistered ») | Tenter | Abandonnée dès la première tentative | Un échec définitif ne se reprend pas |
| CE-06 | Le même lot d'avis déposé deux fois | Déposer | Un seul envoi par canal | Idempotence de la boîte d'envoi (application, PostgreSQL) |
| CE-07 | Le plan de routes laisse une intervention sans route | Optimiser | Le répartiteur et les responsables de l'équipe reçoivent « Une intervention reste à planifier » dans l'application | 6.7 (application, e2e) |
| CE-08 | L'établissement désactive le canal mobile des tournées | Appliquer le plan | Seul le canal dans l'application est déposé | Canal choisi par configuration (application) |
