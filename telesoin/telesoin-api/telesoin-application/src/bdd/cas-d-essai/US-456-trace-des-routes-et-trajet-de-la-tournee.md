# Cas d'essai — US-456 : le tracé des routes est conservé avec le plan, et la tournée l'emporte pour la carte

- **Exigences** : Devis 6.3 (visualiser les routes sur une carte), 6.4 (route consultable sur l'appareil mobile),
  6.6 (la route planifiée reste lisible telle qu'elle a été proposée) — ADR-0104 (après ADR-0062, ADR-0097).
- **Objets essayés** : `PlanifierLesRoutes.optimiser`, `.modifier` et `.plan` (application), qui demandent le tracé
  au port `TraceDeRoute.Calcul` et le gardent avec la version; `TelechargerLaTournee.telecharger`, qui emporte le
  trajet du jour lu par le port `ItineraireDuJour` et le réduit aux visites emportées (`TrajetDeTournee.restreintA`).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/planification/trace-des-routes.feature`.
- **Doubles** : le moteur d'itinéraires à vol d'oiseau (`RoutesEnMemoire.Itineraires`), qui tient le même contrat
  qu'OSRM (`ContratDuMoteurDItineraires`, rejoué contre OSRM en conteneur par `RoutesSurBacASableTest`).
- **Autres preuves** : `RoutesApplicationTest` › tracé; `TourneeApplicationTest` › trajet; `RoutesSurPostgresTest` ›
  traces (Liquibase 144); `TourneeSurPostgresTest` › trajet; Karma `donnees-de-la-carte.spec.ts`; e2e
  `carte-des-routes.spec.ts`; essais de l'application mobile `carte-de-tournee.test.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | inf.a part du CLSC de Rimouski; une visite chez Louise mardi, 12, rue des Érables | Le pilotage optimise les routes de mardi | La route de inf.a porte un tracé qui passe par le CLSC, le 12, rue des Érables, puis revient au CLSC; il est gardé avec la version 1 | 6.3 : la carte dessine le chemin planifié, non des segments droits |
| CE-02 | CE-01 | Le pilotage relit le plan de mardi | Le même tracé, sans nouvelle demande au moteur | 6.6 : la route planifiée se relit telle qu'elle a été proposée |
| CE-03 | CE-01, plus une visite au 150, avenue Rouleau | Le répartiteur met la visite de l'avenue Rouleau en premier dans la route de inf.a | Le tracé de la version 2 passe par le CLSC, l'avenue Rouleau, la rue des Érables, puis le CLSC | 6.2, 6.3 : une route modifiée est retracée dans son nouvel ordre |
| CE-04 | La route du jour de l'intervenante compte la visite chez Louise et la réunion d'équipe, tracé compris | L'intervenante télécharge sa tournée | Le paquet emporte le départ, les deux visites numérotées 1 et 2 dans l'ordre de la route, et le tracé | 6.4 : la route se consulte sur l'appareil |
| CE-05 | La route du jour compte aussi une visite annulée chez Paul | L'intervenante télécharge sa tournée | La visite de Paul n'est pas sur la carte, et le tracé — qui y mènerait — n'est pas emporté | 16.11 : minimisation, rien de plus que la liste |
