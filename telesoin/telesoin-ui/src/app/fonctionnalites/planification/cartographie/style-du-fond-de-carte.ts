import type { StyleSpecification } from 'maplibre-gl';

import { BORDURE_DES_VOIES, COULEUR_DES_NOMS, COULEUR_DES_VOIES, COULEUR_DU_FOND } from './donnees-de-la-carte';

/** Largeur d'une voie selon sa classe (couche « voies » produite par bac-a-sable/tuiles/process.lua). */
const LARGEURS: Readonly<Record<string, number>> = { autoroute: 5, principale: 4, collectrice: 3, locale: 2, service: 1 };

/**
 * Police des noms de voies : les glyphes SDF de Noto Sans, servis à côté de l'archive sous
 * « glyphes/<police>/<plage>.pbf » (bac-a-sable/tuiles/Dockerfile, ADR-0124).
 */
export const POLICE_DES_NOMS = 'Noto Sans Regular';

/** L'adresse des glyphes : le répertoire de l'archive, où le fond de carte les dépose avec elle. */
export function adresseDesGlyphes(archive: string): string {
  return `${archive.slice(0, archive.lastIndexOf('/') + 1)}glyphes/{fontstack}/{range}.pbf`;
}

/**
 * Style du fond de carte (ADR-0097) : une archive PMTiles de tuiles vectorielles, lue en requêtes de plage HTTP sur
 * l'adresse configurée, et les glyphes des noms de voies déposés à côté d'elle (ADR-0124) — ni icône, ni tuile, ni
 * police d'un service tiers. Les numéros de séquence restent des images dessinées dans le navigateur.
 */
export function styleDuFondDeCarte(archive: string): StyleSpecification {
  // Le zoom ne peut figurer qu'au sommet d'une interpolation : la largeur par classe est donc multipliée à chaque palier.
  const parClasse = (bordure: number) =>
    ['match', ['get', 'classe'], ...Object.entries(LARGEURS).flatMap(([classe, base]) => [classe, base + bordure]), 1];
  const largeur = (bordure: number) =>
    ['interpolate', ['linear'], ['zoom'], 10, ['*', 0.5, parClasse(bordure)], 16, ['*', 3, parClasse(bordure)]];
  return {
    version: 8,
    glyphs: adresseDesGlyphes(archive),
    sources: {
      fond: { type: 'vector', url: `pmtiles://${archive}` },
    },
    layers: [
      { id: 'fond', type: 'background', paint: { 'background-color': COULEUR_DU_FOND } },
      {
        id: 'voies-bordure', type: 'line', source: 'fond', 'source-layer': 'voies',
        layout: { 'line-cap': 'round', 'line-join': 'round' },
        paint: { 'line-color': BORDURE_DES_VOIES, 'line-width': largeur(1) },
      },
      {
        id: 'voies', type: 'line', source: 'fond', 'source-layer': 'voies',
        layout: { 'line-cap': 'round', 'line-join': 'round' },
        paint: { 'line-color': COULEUR_DES_VOIES, 'line-width': largeur(0) },
      },
      {
        // Le nom suit la voie à partir du zoom 12 : plus bas, les noms se chevaucheraient et MapLibre les écarterait.
        id: 'noms-des-voies', type: 'symbol', source: 'fond', 'source-layer': 'voies', minzoom: 12,
        filter: ['has', 'nom'],
        layout: {
          'symbol-placement': 'line',
          'text-field': ['get', 'nom'],
          'text-font': [POLICE_DES_NOMS],
          'text-size': ['interpolate', ['linear'], ['zoom'], 12, 11, 16, 14],
          'text-max-angle': 30,
          'symbol-spacing': 300,
        },
        paint: { 'text-color': COULEUR_DES_NOMS, 'text-halo-color': COULEUR_DES_VOIES, 'text-halo-width': 1.5 },
      },
    ],
  } as StyleSpecification;
}
