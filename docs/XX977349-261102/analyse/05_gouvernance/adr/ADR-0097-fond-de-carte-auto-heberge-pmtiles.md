# ADR-0097 — Fond de carte auto-hébergé : archive PMTiles servie en plages HTTP, rendu MapLibre

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigence** : Devis **6.3** (« La SOLUTION affiche les routes sur une carte avec la séquence, les distances et les
  temps de déplacement estimés »)
- **Dépendance externe** : E-11 (service cartographique hébergé au Canada), partie « tuiles »
- **S'appuie sur** : ADR-0062 (routes optimisées sur moteurs libres, schéma sans fond de carte), ADR-0072
- **Story** : US-448
- **Migration** : aucune

## Contexte et problème

L'écran « Routes de l'équipe » (`/routes`) montrait les routes sur un **schéma SVG sans fond de carte** : les points
projetés dans un cadre, sans rue ni repère géographique. Le critère 6.3 demande une **carte**. Les moteurs
d'itinéraires et d'optimisation tournent déjà en conteneur sur l'extrait OpenStreetMap de Rimouski (ADR-0062); manquait
un fond de carte que l'organisme puisse héberger au Canada, sans qu'aucune requête du navigateur ne parte vers un
service de tuiles tiers (adresses des usagers déduites des coordonnées affichées).

## Facteurs de décision

- **Aucune requête vers un tiers** (OpenStreetMap.org, Mapbox…) : la politique de contenu (`connect-src`, `img-src`)
  reste fermée, et un essai le prouve.
- **Sobriété d'exploitation** : le moins de processus possible à surveiller, corriger et sécuriser.
- **Même extrait** que les essais OSRM : un seul jeu de données de référence, versionné, sous licence ODbL.
- **Configuration par environnement**, jamais d'adresse compilée; mode « sans fond de carte » conservé.
- **Accessibilité** : la carte ne porte aucune information absente des tableaux; couleurs à 3:1 au moins sur le fond
  (WCAG 1.4.11), motifs et numéros en plus de la couleur (1.4.1); clavier sans piège (2.1.2).
- Rendu **éprouvable sans WebGL** dans les essais unitaires.

## Options considérées

### Production des tuiles

1. **tilemaker → une archive PMTiles** (retenue). tilemaker lit le PBF (osmium convertit l'extrait XML) et écrit une
   seule archive; configuration Lua de vingt lignes, une couche `voies` classée. 202 101 octets pour Rimouski, octets
   identiques d'une construction à l'autre (images épinglées par condensé). L'emprise est déclarée dans
   `config.json` (`bounding_box`) : l'extrait Overpass n'en porte pas, et une archive aux bornes nulles n'affiche
   aucune tuile — MapLibre ne demande rien hors des bornes annoncées.
2. Planetiler : écartée; plus lourd (JVM, schéma OpenMapTiles complet) et télécharge par défaut des jeux de données
   externes (Natural Earth, littoral) — à neutraliser pour rester hors ligne.
3. Tuiles matricielles (rendu Mapnik) : écartée; un serveur de rendu et une base PostGIS de plus, et des images dont
   on ne contrôle ni le contraste des routes par-dessus ni la densité d'écran.
4. GeoJSON brut des voies : écartée; simple pour Rimouski, mais ne passe pas à l'échelle d'une région (tout est chargé
   d'un coup) et n'est pas un format de tuiles qu'un hébergeur sait servir.

### Service des tuiles

1. **Fichier statique lu en requêtes de plage HTTP** (retenue) : le lecteur `pmtiles` lit l'en-tête, l'index puis
   chaque tuile par `Range: bytes=…` (réponses 206). nginx — déjà le serveur de l'interface — le fait nativement;
   n'importe quel stockage objet canadien aussi. **Aucun serveur de tuiles** ne tourne.
2. Serveur de tuiles en conteneur (martin, tileserver-gl) : écartée; un processus, une image et un port de plus à
   tenir à jour, pour un service que nginx rend déjà.
3. Tuiles servies par l'API Télésoin : écartée; des octets publics (fond de carte) dans un serveur qui porte des
   données de santé, et une charge sans rapport avec son rôle.

### Rendu côté web

1. **MapLibre GL JS 6 + lecteur `pmtiles` 4** (retenue), chargés **à la demande** (1,5 Mo hors du paquet initial),
   derrière un port.
2. Leaflet : écartée; pensé pour les tuiles matricielles, le vectoriel passe par des greffons moins entretenus.
3. OpenLayers : viable, plus volumineux; MapLibre lit directement le protocole `pmtiles://`.

## Décision

- **Tuiles** : `telesoin/bac-a-sable/tuiles/` — `Dockerfile` (osmium → tilemaker → PMTiles; cibles `fichier` et
  `distribution`), `config.json`, `process.lua` (couche `voies` : autoroute, principale, collectrice, locale,
  service), `generer-les-tuiles.sh` (export de l'archive sur le poste par `docker build --output`, dans
  `bac-a-sable/donnees/`, non versionné). L'archive n'est pas versionnée, à une exception : la copie de 200 ko qui sert
  de donnée d'essai à Playwright (`telesoin-ui/e2e/donnees/cartographie/rimouski.pmtiles`), régénérable à l'identique.
- **Service** : profil `cartographie` de `telesoin/docker-compose.yml` — le service `tuiles` construit l'archive,
  la recopie dans le volume `fond-de-carte` puis s'arrête (`network_mode: none`); l'interface monte ce volume en
  lecture seule sous `/tuiles/`. `nginx.conf` : `location /tuiles/` sans compression à la volée (une plage porte sur
  les octets du fichier), revalidée par ETag; `location ~* \.mjs$` servie en `text/javascript` (nginx ne connaît pas
  l'extension, et un module de fil d'exécution sous un autre type est refusé).
- **Configuration** : `fondDeCarte` dans `assets/configuration.json`, écrit au démarrage depuis
  `TELESOIN_FOND_DE_CARTE` (`point-entree.sh`). Vide (défaut) : l'écran garde le schéma de l'ADR-0062. Une archive
  hébergée sur une autre origine déclare celle-ci dans `TELESOIN_TUILES_ORIGINE`, seule ajoutée à `connect-src`.
- **Politique de contenu inchangée** : le fil d'exécution de MapLibre (`maplibre-gl-worker.mjs`) est copié dans
  `assets/cartographie/` par `angular.json` et désigné par `setWorkerUrl` — même origine, sans `blob:` ni `data:` dans
  `worker-src`; aucune police ni planche d'icônes n'est demandée (`glyphs` et `sprite` absents du style).
- **Interface** (`telesoin-ui/src/app/fonctionnalites/planification/cartographie/`) :
  - `donnees-de-la-carte.ts` (logique pure) : un tracé par route (départ, visites dans l'ordre, retour), repères
    numérotés, emprise; couleurs (`COULEURS_DES_ROUTES`, partagées avec le schéma) et motifs de trait par route;
    `rapportDeContraste` (WCAG).
  - `style-du-fond-de-carte.ts` : fond `#f5f7fa`, voies blanches bordées `#d3d9e0`, une seule source `pmtiles://`.
  - `repere-de-visite.ts` : les numéros de séquence sont des **images dessinées dans le navigateur** (disque blanc
    cerclé de la couleur de la route, chiffre `#1a1a1a`) — pas de police à héberger; le départ est un carré plein.
  - Port `RenduCartographique` (`rendu-cartographique.ts`) et jeton `ARCHIVE_DU_FOND_DE_CARTE`; adaptateur
    `RenduMapLibre` (`rendu-maplibre.ts`), choisi dans `app.config.ts`; bibliothèques chargées par le jeton
    `CHARGEUR_DES_BIBLIOTHEQUES`, que les essais remplacent par un double sans WebGL.
  - Composant `CarteDesRoutes` : carte (molette laissée à la page, flèches et `+`/`-` au clavier, boutons « Zoom
    avant » et « Zoom arrière »), **légende** en liste (échantillon de trait sur fond de carte, visites, km, min de
    trajet), attribution « © les contributeurs d'OpenStreetMap, ODbL » sous la carte; si la carte ne peut s'afficher
    (WebGL absent, archive illisible), un message d'état le dit et les tableaux restent.
- **Géométrie** : segments droits entre les étapes. Le plan conservé (ADR-0062) ne porte pas la géométrie
  d'itinéraire d'OSRM; la légende le dit (« reliées en ligne droite »).

## Accessibilité

- La carte n'est **pas l'alternative** : chaque route garde son tableau (rang, lieu, heures, trajet, distance).
- Canvas étiqueté (`role="region"`, « Carte des routes : flèches pour déplacer, plus et moins pour zoomer »); Tab en
  sort (essai e2e).
- Contrastes **calculés** (essai unitaire) : chaque couleur de route ≥ 3:1 sur le fond, les voies et leur bordure
  (minimum 3,46:1, `#8a6d00` sur `#d3d9e0`); chiffres des repères 16:1 sur le blanc. L'échantillon de légende est
  posé sur le fond de carte, et garde son contraste dans les deux thèmes.
- Cinq motifs de trait distincts : la couleur n'est jamais seule à distinguer deux routes.

## Essais

- Karma : `donnees-de-la-carte.spec.ts`, `style-du-fond-de-carte.spec.ts`, `repere-de-visite.spec.ts`,
  `rendu-maplibre.spec.ts` (double de MapLibre : options, protocole et fil d'exécution enregistrés une fois, couches,
  images réemployées, erreur avant chargement, destruction), `carte-des-routes.spec.ts` (légende, attribution, états,
  plan changé pendant l'ouverture, destruction).
- Playwright `carte-des-routes.spec.ts` : la page tourne **sous la politique de contenu de production** (lue dans
  `politique-contenu.conf`); toute requête hors de l'origine de l'application est refusée et fait échouer l'essai;
  l'archive est servie en 206 et lue par plages (jamais entière); carte prête, légende, attribution, clavier sans
  piège; axe-core sans violation et aucun débordement ni recouvrement aux quatre largeurs, avant et après une
  modification du plan; archive illisible → message et tableaux.
- Constat manuel du 2026-11-24 (non automatisé) : `docker compose --profile cartographie run tuiles` remplit le
  volume; nginx 1.27, avec les deux `location` ajoutées, y répond `206 Partial Content` avec `Content-Range` et
  `ETag`, et sert `.mjs` en `text/javascript`.

## Conséquences

- Positives : 6.3 démontrable sur un vrai fond de carte, sans service tiers ni serveur de tuiles; la même archive
  se dépose chez n'importe quel hébergeur canadien qui sert des fichiers statiques (stockage objet, CDN régional);
  le port admettrait un autre moteur de rendu.
- Négatives : pas de noms de rues (aucune police hébergée); couche des voies seulement, l'extrait ne contenant
  qu'elles; tracés en ligne droite; la carte exige WebGL (repli : message et tableaux).
- Hébergement au Canada **non démontré** : il dépend de l'hébergeur que l'organisme retiendra (E-11).

## Restes

1. Hébergeur canadien des tuiles (et des moteurs OSRM, VROOM, géocodeur) à retenir avec l'organisme (question 6.1).
2. Extrait de la région desservie complète, avec eau, bâtiments et toponymes; polices (glyphes) hébergées pour les
   noms de rues.
3. Géométrie d'itinéraire OSRM conservée avec le plan, pour des tracés qui suivent les rues.
4. Carte de la tournée dans l'application mobile (6.4) : non livrée.
