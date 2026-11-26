# ADR-0125 — Noms des voies sur le fond de carte, par des glyphes hébergés avec l'archive

- **Statut** : Proposé
- **Date** : 2026-11-25
- **Exigence** : Devis **6.3** (routes sur une carte), **6.4** (route remise à l'intervenant)
- **S'appuie sur** : ADR-0097 (fond de carte auto-hébergé, PMTiles), ADR-0104 (tracés par les rues, carte mobile)
- **Migration** : aucune
- **Story** : US-495

## Contexte et problème

Le fond de carte n'écrivait aucun nom de rue : MapLibre dessine le texte avec des **glyphes SDF** (`glyphs:
…/{fontstack}/{range}.pbf`), et ADR-0097 n'en hébergeait pas, pour ne dépendre d'aucun service tiers (les styles
publics pointent vers des serveurs de polices externes). Sans noms, la carte se lisait mal hors du tableau.

Il fallait des glyphes sous licence libre, obtenables sans service externe autre que le registre npm déjà joignable,
reproductibles, et servis par le même nginx que l'archive.

## Décision

- **Paquet npm `smp-noto-glyphs` 2.0.0** (Digital Democracy, MIT; glyphes SDF de GoNotoKurrent, assemblage des polices
  Noto Sans sous SIL OFL 1.1) : plages PBF prêtes (latin, latin étendu, ponctuation, etc.), produites par
  `build_pbf_glyphs`. L'étape `glyphes` de `bac-a-sable/tuiles/Dockerfile` le récupère par `npm pack`, **vérifie son
  empreinte SHA-256** (`bd45ba89…c881`), décompresse les plages dans `glyphes/Noto Sans Regular/<plage>.pbf` et y joint
  `LICENCE-DES-GLYPHES.md`. Les cibles `fichier` et `distribution` livrent l'archive **et** ses glyphes; le volume
  `fond-de-carte` les sert sous `/tuiles/glyphes/` (même `location` nginx, mêmes en-têtes, même origine).
- **Tuiles** : `process.lua` ajoute l'attribut `nom` (`name` d'OpenStreetMap) à la couche `voies`.
- **Style web et mobile** : `glyphs` = répertoire de l'archive + `glyphes/{fontstack}/{range}.pbf` (une archive
  déplacée chez l'hébergeur emporte ses glyphes, sous la même origine `connect-src`); couche `noms-des-voies`
  (`symbol-placement: line`, à partir du zoom 12, Noto Sans Regular), texte `#3b4654` sur halo blanc : ≥ 4,5:1 contre le
  fond, la voie et sa bordure, vérifié par calcul.

## Options écartées

- **Générer les glyphes depuis une police libre** (`@fontsource/noto-sans` + `opentype.js` + champ de distance codé
  ici) : faisable en JS pur, mais un générateur SDF maison à maintenir et à éprouver, pour un résultat équivalent au
  paquet prêt.
- **`fontnik`** : module natif (node-gyp), non « pur JS », construction fragile.
- **Paquets ou dépôts de glyphes OpenMapTiles / Protomaps** : absents du registre npm (`@openmaptiles/fonts`,
  `@protomaps/basemaps-assets` : 404); hébergés sur GitHub, hors du registre joignable.
- **Serveur de polices tiers** (`fonts.openmaptiles.org`, `protomaps.github.io`…) : contraire à ADR-0097 et à la
  politique de contenu (`connect-src 'self'`).

## Conséquences

- Les noms s'écrivent le long des voies; MapLibre ne demande que les plages des caractères affichés (Rimouski :
  0-255 seulement). Une plage absente du paquet (CJK, hangeul) répond 404 et ses caractères ne s'affichent pas.
- L'archive d'essai `e2e/donnees/cartographie/rimouski.pmtiles` est régénérée (avec les noms) et la plage `0-255` est
  jointe aux données e2e; l'essai `carte-des-routes.spec.ts` exige qu'elle soit demandée, sur l'origine de
  l'application, sous la politique de production.
- 5,8 Mo de glyphes dans le volume du fond de carte (47 plages); la licence OFL voyage avec eux.
- Mobile : même style; non éprouvé sur appareil (construction native, E-21), comme le reste de la carte mobile.
