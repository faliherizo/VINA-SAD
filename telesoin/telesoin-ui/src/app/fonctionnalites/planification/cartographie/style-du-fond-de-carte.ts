import type { StyleSpecification } from 'maplibre-gl';

import { BORDURE_DES_VOIES, COULEUR_DES_VOIES, COULEUR_DU_FOND } from './donnees-de-la-carte';

/** Largeur d'une voie selon sa classe (couche « voies » produite par bac-a-sable/tuiles/process.lua). */
const LARGEURS: Readonly<Record<string, number>> = { autoroute: 5, principale: 4, collectrice: 3, locale: 2, service: 1 };

/**
 * Style du fond de carte (ADR-0097) : une archive PMTiles de tuiles vectorielles, lue en requêtes de plage HTTP sur
 * l'adresse configurée, et rien d'autre — ni police, ni icône, ni tuile d'un service tiers. Aucun libellé n'y figure,
 * faute de polices hébergées : les numéros de séquence sont des images dessinées dans le navigateur.
 */
export function styleDuFondDeCarte(archive: string): StyleSpecification {
  // Le zoom ne peut figurer qu'au sommet d'une interpolation : la largeur par classe est donc multipliée à chaque palier.
  const parClasse = (bordure: number) =>
    ['match', ['get', 'classe'], ...Object.entries(LARGEURS).flatMap(([classe, base]) => [classe, base + bordure]), 1];
  const largeur = (bordure: number) =>
    ['interpolate', ['linear'], ['zoom'], 10, ['*', 0.5, parClasse(bordure)], 16, ['*', 3, parClasse(bordure)]];
  return {
    version: 8,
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
    ],
  } as StyleSpecification;
}
