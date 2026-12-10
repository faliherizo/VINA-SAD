# ADR-0207 — Le tracé de la route exécutée se recueille derrière un réglage de l'établissement, éteint par défaut

- **Statut** : Accepté
- **Date** : 2026-12-09
- **Exigences** : Devis **6.6** (« conserve la route planifiée, la route exécutée et les motifs des écarts »);
  Loi 25 / LPRPSP (minimisation et conservation limitée des renseignements de localisation); WCAG 2.2 AA /
  SGQRI 008 3.0 (dessin comparé)
- **S'appuie sur** : ADR-0070 (route exécutée et motifs d'écart), ADR-0103 (tolérance de 250 m, arrondi de 50 m,
  `ReglesDePosition`), ADR-0104 (tracé des routes planifiées en polyligne), ADR-0118 (tournée hors ligne, coffre
  chiffré, synchronisation)
- **Migration** : Liquibase 247 (`position_de_route_executee`, cloisonnée par établissement)
- **Story** : US-605

## Contexte et problème

Depuis ADR-0070, la route exécutée se compare au plan par les **heures et l'ordre réels** des visites, tirés des
services rendus confirmés. Le chemin réellement parcouru, lui, n'était recueilli nulle part : aucune position de
l'intervenante n'était conservée. Le critère 6.6 demande de conserver la route exécutée; mais suivre la position
d'une employée pendant sa tournée touche sa vie privée et relève d'une décision de l'organisme (consultation
syndicale, évaluation des facteurs relatifs à la vie privée). Ce qui revient à l'organisme doit devenir un
**réglage**, jamais une fonction absente.

## Options envisagées

1. **Ne rien recueillir** (statu quo) : le critère 6.6 reste partiel par manque de fonction; rejetée.
2. **Recueillir en continu, toujours** : contraire à la minimisation, impose un choix qui appartient à
   l'organisme; rejetée.
3. **Suivi en direct (position poussée au serveur en temps réel)** : exige le réseau sur le terrain, contredit le
   mode hors ligne (ADR-0050, ADR-0118) et expose une surveillance en direct que l'exigence ne demande pas; rejetée.
4. **Réglage de l'établissement, éteint par défaut ; relevés minimisés, envoyés avec la synchronisation, conservés
   pour une durée bornée** (retenue).

## Décision

- **Réglages du module terrain** (`ConfigurationModules.moduleTerrain`) :
  - `traceDeLaRouteExecutee` (booléen, **faux par défaut**) ;
  - `traceDeLaRouteExecuteeConservationJours` (de 1 à 90, 30 par défaut) ;
  - `traceDeLaRouteExecuteePasMetres` (pas de la grille, de 50 à 1 000 m, 50 par défaut, bornes de
    `ReglesDePosition`).
  Objet valeur `D/route/ReglesDeLaTraceExecutee`, lu par `ReglesDeLaTourneeDeLEtablissement.traceSelon`.
- **Appareil** : le paquet de tournée (`GET /api/terrain/tournee`) porte `traceExecutee {recueillie, pasMetres}`.
  Allumé, l'application relève la position **au premier plan seulement**, toutes les deux minutes, **pendant la
  tournée** (de la première visite commencée à la dernière visite non confirmée) ; un relevé dont l'incertitude
  dépasse 250 m est écarté ; le point est arrondi à la grille avant d'être écrit dans le coffre chiffré
  (`traceEnAttente`), puis envoyé à la synchronisation. Éteint, rien n'est relevé.
- **Serveur** : `POST /api/terrain/positions` (permission `terrain.saisies.synchroniser`, rôle intervenant ; au
  plus 2 000 positions par envoi ; journalisé `RECUEILLIR_LA_TRACE_DE_LA_TOURNEE`). Le cas d'utilisation
  `RecueillirLaTraceExecutee` refuse l'envoi si le réglage est éteint (422), ignore les positions futures au-delà
  de la dérive tolérée et les jours hors conservation, **minimise de nouveau** (filtre d'incertitude, grille,
  points consécutifs identiques fusionnés — `D/route/TraceExecutee`), enregistre par intervenant et par jour de
  façon idempotente, puis **efface les jours échus** de l'établissement. L'effacement physique est l'objet même
  de la conservation bornée (exception déclarée à `AucuneSuppressionPhysiqueArchitectureTest`).
- **Lecture** : `GET /api/planification/equipes/{equipe}/routes/execution` porte `traceRecueillie` et, par
  route, `tracePlanifie` et `traceExecutee {polyligne, positions, premiere, derniere}`, restreint à la fenêtre de
  la tournée de ce jour. Écran : composant `ts-trace-comparee` (dessin SVG `role="img"` avec résumé textuel ;
  planifié en trait plein, exécuté en pointillés, légende écrite). Éteint, l'écran dit que le tracé n'est pas
  recueilli et pourquoi.

## Conséquences

- Positives : le critère 6.6 dispose de sa fonction ; l'organisme décide par un réglage, sans livraison ; ce qui
  est conservé est grossi à la grille, borné dans le temps et cloisonné par établissement (RLS).
- Négatives : pas de relevé en arrière-plan (écran éteint) — volontaire, la permission de localisation en
  arrière-plan étant plus intrusive et plus difficile à justifier ; le tracé est donc lacunaire si l'application
  n'est pas ouverte. L'effacement des jours échus n'a lieu qu'à un envoi de l'établissement : un établissement
  qui éteint le réglage garde ses positions jusqu'au prochain envoi ou jusqu'à la purge planifiée à prévoir.
- Restent à l'organisme : la décision d'allumer (vie privée, consultation) et le service cartographique de
  production (E-11).
- Vérification : `TraceExecuteeTest`, `RecueillirLaTraceExecuteeTest`, `TourneeApplicationTest`,
  `RoutesApplicationTest` › Execution, BDD `trace-de-la-route-executee.feature` (US-605, 7 scénarios),
  `TraceDeTourneeControllerTest`, `TraceExecuteeSurPostgresTest`, Karma `route-executee.spec.ts` et
  `trace-comparee.spec.ts`, essai mobile `trace-de-tournee.test.ts`, e2e `trace-de-la-route-executee.spec.ts`.
