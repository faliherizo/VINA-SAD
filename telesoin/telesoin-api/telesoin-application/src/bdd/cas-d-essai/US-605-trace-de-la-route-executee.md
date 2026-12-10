# Cas d'essai — US-605 : le tracé de la route exécutée, derrière un réglage éteint par défaut (application)

- **Exigence** : Devis 6.6 — « La SOLUTION conserve la route planifiée, la route exécutée et les motifs des écarts. »
  Le recueil des positions est un choix de vie privée de l'organisme : il devient un réglage du module « terrain »
  (`traceDeLaRouteExecutee`, éteint par défaut), jamais une fonction absente — ADR-0207 (après ADR-0070, ADR-0103,
  ADR-0104).
- **Objets essayés** : `RecueillirLaTraceExecutee.recueillir` (`POST /api/terrain/positions`), qui garde les positions
  minimisées (`TraceExecutee.minimiser`) au jour de la tournée et oublie les jours passés au-delà de la conservation;
  `SuivreLaRouteExecutee.executee` (`GET /api/planification/equipes/{equipe}/routes/execution`), qui rend le tracé
  planifié et le tracé exécuté, borné à la tournée (`TraceExecutee.pendant`); `TelechargerLaTournee.telecharger`, qui
  annonce le réglage à l'appareil.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/planification/trace-de-la-route-executee.feature`.
- **Doubles** : `RoutesEnMemoire.TracesExecutees`, qui tient le contrat du dépôt JDBC (un instant déjà reçu ne
  s'ajoute pas; rejoué sur PostgreSQL par `TraceExecuteeSurPostgresTest`).
- **Autres preuves** : `TraceExecuteeTest` (domaine), `RecueillirLaTraceExecuteeTest`, `RoutesApplicationTest` ›
  route exécutée, `TourneeApplicationTest` › paquet, `TraceDeTourneeControllerTest`, Karma `route-executee.spec.ts`,
  essais de l'application mobile `trace-de-tournee.test.ts`, e2e `trace-de-la-route-executee.spec.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | L'établissement n'a rien réglé | inf.a envoie une position relevée à 9 h 45 | Refus « ne recueille pas le tracé »; aucune position gardée; le paquet de tournée annonce le recueil éteint | 6.6, vie privée : éteint par défaut, rien n'est relevé ni gardé |
| CE-02 | Recueil allumé, grille de 50 m | inf.a envoie trois positions : 9 h 45, 9 h 46 à quelques mètres, 10 h 10 | Deux positions gardées, ramenées sur la grille; le renvoi du même lot n'en garde aucune de plus | 16.11, minimisation : grille de 50 m au moins, doublons écartés, envoi idempotent |
| CE-03 | Recueil allumé | inf.a envoie une position d'incertitude 900 m | Aucune position gardée | ADR-0103 : au-delà de la tolérance de 250 m, une position ne dit rien d'utile |
| CE-04 | Recueil allumé, conservation de 3 jours; un tracé de inf.b gardé il y a 5 jours | inf.a envoie une position d'il y a 4 jours et une de ce matin | Seule celle de ce matin est gardée; le tracé de inf.b est oublié | Conservation bornée : au-delà du réglage, la trace s'oublie |
| CE-05 | Recueil allumé; inf.a a fait la visite du 12, rue des Érables de 9 h 40 à 10 h 20; positions à 9 h 30, 9 h 45, 10 h 10, 10 h 30 | Le pilotage compare la route au réalisé | La route porte son tracé planifié et un tracé exécuté de 2 positions, de 9 h 45 à 10 h 10 | 6.6 : le tracé exécuté se borne à la tournée — rien avant la première visite ni après la dernière |
| CE-06 | CE-05, puis l'établissement éteint le recueil | Le pilotage compare la route au réalisé | Le tracé exécuté n'est plus montré, et la vue dit que le recueil est éteint | 6.6 : éteint, rien n'est lu |
| CE-07 | Recueil allumé | Une personne sans la permission de synchroniser envoie une position | Accès refusé | Refus par défaut : seule l'intervenante, pour elle-même |
