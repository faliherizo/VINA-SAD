# ADR-0104 — Tracé des routes conservé avec le plan, et carte de la tournée sur l'application mobile

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigences** : Devis **6.3** (routes sur une carte, avec la séquence, les distances et les temps de déplacement),
  **6.4** (route consultable sur l'appareil mobile de l'intervenant), **6.6** (comparaison de la route planifiée et
  de la route exécutée)
- **Dépendances externes** : E-11 (service cartographique hébergé au Canada), E-21 (démonstration sur appareils réels)
- **S'appuie sur** : ADR-0050 (tournée hors ligne), ADR-0062 (routes sur moteurs libres), ADR-0070 (route exécutée),
  ADR-0073 (modification à la main), ADR-0097 (fond de carte PMTiles auto-hébergé)
- **Story** : US-456
- **Migration** : Liquibase 144 (`144-trace-des-routes.sql`)

## Contexte et problème

L'ADR-0097 a posé un vrai fond de carte sous l'écran `/routes`, mais laissé deux restes :

1. **Les tracés reliaient les étapes en ligne droite.** Le plan conservé (ADR-0062) ne gardait que la séquence, les
   heures, les durées et les distances; la géométrie que le moteur d'itinéraires suit sur le réseau routier était
   perdue. Une ligne droite traverse le fleuve ou un pâté de maisons : elle ne montre pas la route planifiée.
2. **L'application mobile n'avait pas de carte** : l'onglet « Tournée » listait l'horaire (ADR-0050) sans montrer la
   route du jour.

## Facteurs de décision

- **La route planifiée se relit telle qu'elle a été proposée** (6.6, plans en ajout seul) : le tracé fait partie de la
  version, il n'est pas recalculé à la lecture — un moteur mis à jour donnerait un autre chemin.
- **Minimisation** (16.11) : rien n'est ajouté au paquet de tournée qui ne soit déjà emporté; aucun renseignement de
  santé sur la carte.
- **Aucune requête vers un service tiers**, ni du navigateur ni de l'application mobile.
- **Hors ligne d'abord** (6.8) : sans réseau, la carte se retire proprement; la liste chiffrée reste.
- **Accessibilité** : la carte est un complément visuel; la liste (mobile) et les tableaux (web) restent
  l'alternative complète. Cibles de 44 points sur l'appareil de terrain.
- **Ports et contrats** : le moteur d'itinéraires garde un contrat unique, rejoué contre OSRM réel et le double.

## Options considérées

### Où prendre la géométrie

1. **Service `route` d'OSRM, une requête par route planifiée** (retenue) : `GET /route/v1/driving/{départ;visites;
   retour}?overview=full&geometries=polyline&steps=false`. Même moteur, même adresse que la matrice; seules des
   coordonnées partent. Une route en plus par intervenant et par optimisation.
2. Géométrie rendue par VROOM (`options.g`) : écartée; VROOM n'interroge plus OSRM puisqu'on lui fournit la matrice
   (ADR-0062), et l'activer l'obligerait à connaître l'adresse du moteur d'itinéraires.
3. Recalcul à la lecture : écarté; contredit 6.6 (la route planifiée se réécrirait au gré du moteur) et fait dépendre
   chaque consultation, et le paquet de tournée, de la disponibilité d'OSRM.

### Où la ranger

1. **Deux colonnes de texte sur `retour_de_route`** (retenue; une ligne par route) : `trace` (géométrie) et
   `passages` (départ, visites, retour), chacune en **polyligne encodée de précision 5**, NULL ensemble ou
   renseignées ensemble (contrainte). Aucune ligne existante ne change; une version antérieure reste sans tracé.
2. Table `trace_de_route` séparée : écartée; une jointure de plus pour une relation un-à-un, et un cloisonnement RLS de
   plus à poser.
3. Type géométrique PostGIS : écarté; une extension de plus à exploiter pour un objet qu'on ne fait que relire.
4. GeoJSON en `jsonb` : écarté; dix fois plus volumineux pour le même tracé, sans requête spatiale qui le justifie.

### Carte mobile

1. **MapLibre React Native 11.5.1** (retenue), installé par `npm install` avec son greffon de configuration Expo :
   MapLibre Native (Android 13.6, iOS 6.31) lit `pmtiles://` directement — **la même archive** que le web, servie par
   nginx en plages HTTP. Pas de télémétrie, ni logo ni bouton d'attribution vers un site tiers.
2. WebView + MapLibre GL JS servi localement : écartée; une deuxième pile de rendu à embarquer (1,5 Mo), un pont de
   messages à sécuriser, et une politique de contenu à tenir dans la WebView.
3. Image statique produite par le serveur : écartée; un service de rendu de plus, et une image qui ne zoome pas.

## Décision

### Serveur

- **Domaine** (`domain/route`) : `Polyligne` (encodage et décodage précision 5, refus d'une polyligne tronquée ou hors
  de l'alphabet); objet valeur `TraceDeRoute(polyligne, passages)` et **port `TraceDeRoute.Calcul`**
  (`Optional<TraceDeRoute> par(passages)` : au moins deux passages, aucun tracé si le réseau ne les relie pas, moteur
  injoignable → `IllegalStateException`, comme la matrice); `PlanDeRoutes.Route` porte un `Optional<TraceDeRoute>`
  (constructeur sans tracé conservé, `avecTrace`). `DepotRoutes.routeDe(contexte, intervenant, jour)` : la route de la
  personne dans la dernière version du plan de son équipe (la plus récente si plusieurs équipes).
- **Domaine** (`domain/tournee`) : `TrajetDeTournee` (départ, visites dans l'ordre avec leur position, tracé) et sa
  règle de **minimisation** `restreintA(visites emportées)` : une visite non emportée est retirée, et le tracé — qui y
  mènerait — avec elle; port de lecture `ItineraireDuJour`.
- **Application** : `PlanifierLesRoutes` trace chaque route **qui n'en a pas** après l'optimisation et la modification à
  la main (une route reprise telle quelle garde le sien), départ → visites → arrivée de l'intervenant; une route sans
  intervenant disponible ou dont une visite n'est plus à placer reste sans tracé. `VueRoute.trace` (polyligne ou
  `null`). `TelechargerLaTournee` emporte `VuePaquet.trajet` : la route d'**aujourd'hui** seulement, réduite aux
  visites non annulées du jour; aucun appel si rien n'est emporté aujourd'hui.
- **Infrastructure** : adaptateur `TraceOsrm` (codes `NoRoute`/`NoSegment` → aucun tracé; autre code, réponse sans
  géométrie ou statut d'erreur → refus nommé); `ConfigurationDesRoutes` le branche sur `telesoin.routes.itineraires`
  (indisponible et nommé sans adresse); `DepotRoutesJdbc` écrit et relit les deux colonnes (filtre d'intervenant lié,
  jamais concaténé). Adaptateur de tournée `AdaptateursDeLaTournee.itineraire` sur le port des routes : positions des
  visites lues dans les points de passage du tracé; une route sans tracé n'a pas de carte.
- **OpenAPI** : engendrée des contrôleurs (ADR-0049) — `VueRoute.trace` et `VuePaquet.trajet` (`VueTrajet`,
  `VueArret`) y paraissent dans le même changement.

### Web (`/routes`)

- `cartographie/polyligne.ts` décode la polyligne (multiplications plutôt que décalages de bits, qui tronquent à 32
  bits en JavaScript); `donneesDeLaCarte` dessine le **chemin par les rues** quand la route en a un, sinon les segments
  droits; l'emprise couvre départs, visites et tracés. La légende dit pour chaque route « tracé par les rues » ou
  « visites reliées en ligne droite » : le dessin ne dit rien que le texte ne dise.

### Mobile (onglet « Tournée »)

- `src/intervenant/carte-de-tournee.ts` (sans React Native, essayé sous Node) : `etatDeLaCarte` — la carte se montre
  avec un fond configuré, la route **du jour** et le réseau; sinon une raison nommée (`sans-fond`, `sans-trajet`,
  `autre-jour`, `hors-ligne`) et un message qui dit que la liste demeure; `donneesDeLaCarte` (tracé ou segments,
  pastilles numérotées décrites par rang, heure et service — comme la liste); `styleDeLaCarte` : une source
  `pmtiles://`, les voies, le tracé (plein par les rues, en tirets en ligne droite) et le départ — **ni `glyphs` ni
  `sprite`**; `adresseDuFondDeCarte` : `EXPO_PUBLIC_FOND_DE_CARTE`, chemin sur le serveur de l'API ou adresse absolue,
  en clair seulement vers le poste de développement.
- `src/composants/CarteDeTournee.tsx` : résumé pour les lecteurs d'écran (la carte est une image, ses descendants
  cachés), légende et attribution OpenStreetMap écrites sous la carte; MapLibre chargé **à la demande**
  (`CarteMapLibre.tsx`) et seulement si le module natif est installé (absent d'Expo Go); un échec de chargement ou de
  rendu se retire en le disant. `CarteDeTournee.web.tsx` : l'export web (essais de mise en page) dit que la carte est
  indisponible. Aucune permission de localisation : la position de l'appareil n'est ni lue ni montrée (permissions
  bloquées dans `app.json`).
- Écran `MaTournee` : la carte de la route du jour précède la liste; l'état du réseau est suivi par NetInfo.

## Minimisation (16.11)

La position d'une visite est la localisation de l'**adresse déjà emportée** avec elle; la carte ne porte ni nom, ni
consigne, ni plan, ni service rendu. Le trajet n'est emporté que pour aujourd'hui, et se réduit aux visites non
annulées que le paquet emporte : une visite annulée, ou d'un autre intervenant, n'y figure pas, et le tracé qui y
mènerait est laissé de côté. Il est chiffré au coffre avec le reste du paquet et s'efface à la même échéance.

## Essais

- **Contrat du moteur d'itinéraires** (`ContratDuMoteurDItineraires`, application) : matrice carrée, nulle sur la
  diagonale, au moins la distance à vol d'oiseau; tracé qui part du premier passage, finit au dernier, passe par
  chacun (à 400 m près : le moteur ramène le point au réseau) et n'est pas plus court que la ligne droite; refus de
  moins de deux passages. **Rejoué contre** le double à vol d'oiseau (`ItinerairesEnMemoireTest`) et **OSRM 5.27.1 en
  conteneur** sur le réseau de Rimouski (`RoutesSurBacASableTest`, qui étend le contrat).
- Unitaires : `TraceDeRouteTest`, `TrajetDeTourneeTest` (domaine), `RoutesApplicationTest` › tracé,
  `TourneeApplicationTest` › trajet et minimisation, `AdaptateursDeRoutesEnDefautTest` › tracé, `ConfigurationDesRoutesTest`.
- PostgreSQL réel (Testcontainers) : `RoutesSurPostgresTest` › traces (relecture, route d'un intervenant d'une équipe
  à l'autre, cloisonnement, contrainte de Liquibase 144); `TourneeSurPostgresTest` › trajet (paquet, minimisation,
  route sans tracé).
- BDD : `US-456-trace-des-routes-et-trajet-de-la-tournee.md` puis `trace-des-routes.feature` (application).
- Web : Karma (`polyligne.spec.ts`, `donnees-de-la-carte.spec.ts`, `carte-des-routes.spec.ts`); Playwright
  `carte-des-routes.spec.ts` sous la politique de production, aucune requête externe, axe et quatre largeurs, légende
  « tracé par les rues » avant et après modification.
- Mobile : `carte-de-tournee.test.ts` (`npm test`, 100 % du fichier), cas d'essai
  `src/intervenant/essais/cas-d-essai-carte-de-tournee.md`; `npm run verifier`.

## Conséquences

- Positives : la carte montre le chemin planifié; la version du plan le garde (6.6); l'intervenant voit sa route du
  jour sur son appareil, sur le même fond auto-hébergé, sans service tiers; la liste reste l'alternative accessible et
  hors ligne.
- Négatives : une requête au moteur par route tracée (quelques millisecondes sur OSRM); les plans antérieurs restent
  en ligne droite (repris après coup par l'ADR-0144, sans réécrire leur version); la carte mobile exige une **construction native** (EAS ou `expo prebuild`) — Expo Go ne l'affiche
  pas et le dit; l'onglet sans réseau n'a pas de carte (aucune tuile n'est gardée hors ligne, par choix de
  minimisation et de sobriété).
- `npm audit` : la dépendance n'ajoute aucune vulnérabilité propre; celles signalées viennent de l'outillage Expo
  déjà présent.

## Restes

1. **Route exécutée (6.6)** : l'existant ne connaît que les heures réelles et l'ordre réel des visites (ADR-0070),
   pas la trace parcourue — aucune position n'est recueillie, et en recueillir est une décision de vie privée à part.
   Le tracé de la route exécutée n'est donc pas dessiné.
2. **Hébergeur canadien** des tuiles et du moteur d'itinéraires (E-11).
3. **Démonstration sur appareils réels** (Android, iOS) d'une construction native signée (E-21) : non faite.
4. Tuiles pour la consultation hors ligne : écartées pour l'instant (volume, effacement à l'échéance à concevoir).
