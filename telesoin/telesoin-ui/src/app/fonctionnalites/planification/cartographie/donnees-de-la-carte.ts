import type { VueRoute } from '../routes';
import { decoderLaPolyligne } from './polyligne';

/** Longitude puis latitude, dans l'ordre de GeoJSON et de MapLibre. */
export type Position = readonly [number, number];

/**
 * Couleurs des routes, partagées par le schéma et la carte (critère 6.3, ADR-0062, ADR-0097). Chacune contraste à plus
 * de 3:1 avec le fond de carte et avec les voies (WCAG 1.4.11), vérifié par calcul dans les essais.
 */
export const COULEURS_DES_ROUTES = ['#0b5cad', '#a2410e', '#2f7a2f', '#7a2f7a', '#8a6d00'] as const;

/**
 * Motif de trait de chaque route, en largeurs de trait : la couleur n'est jamais le seul moyen de distinguer deux routes
 * (WCAG 1.4.1). Le premier est plein.
 */
export const MOTIFS_DES_ROUTES: readonly (readonly number[])[] = [[], [3, 1.5], [1, 1.5], [4, 1.5, 1, 1.5], [2, 2]];

/** Fond de carte et voies : couleurs propres à la carte, claires quel que soit le thème de l'application. */
export const COULEUR_DU_FOND = '#f5f7fa';
export const COULEUR_DES_VOIES = '#ffffff';
/** Bordure des voies, plus foncée que le fond pour que le réseau se lise sans concurrencer les routes. */
export const BORDURE_DES_VOIES = '#d3d9e0';
/**
 * Noms des voies (ADR-0124) : texte foncé sur un halo de la couleur des voies, pour se lire à 4,5:1 au moins sur le
 * fond, sur la voie et sur sa bordure (WCAG 1.4.3), vérifié par calcul dans les essais.
 */
export const COULEUR_DES_NOMS = '#3b4654';

export interface RouteDessinee {
  readonly intervenant: string;
  readonly couleur: string;
  readonly motif: readonly number[];
  /**
   * Le chemin sur le réseau routier, tel que le moteur d'itinéraires l'a planifié (ADR-0104); à défaut — plan antérieur
   * au tracé, tracé illisible —, départ, visites dans l'ordre et retour au départ, en segments droits.
   */
  readonly trace: readonly Position[];
  /** Vrai si le tracé suit le réseau routier; faux s'il relie les visites en segments droits. */
  readonly surLeReseau: boolean;
  readonly depart: Position;
  readonly visites: number;
  readonly distanceKm: number;
  readonly trajetMinutes: number;
}

export interface RepereDeVisite {
  readonly intervenant: string;
  readonly rang: number;
  readonly couleur: string;
  readonly position: Position;
}

export interface DonneesDeLaCarte {
  readonly routes: readonly RouteDessinee[];
  readonly reperes: readonly RepereDeVisite[];
  /** Coin sud-ouest puis nord-est de tous les points; null s'il n'y a rien à montrer. */
  readonly emprise: readonly [Position, Position] | null;
}

/**
 * Ce que la carte montre d'un plan : un tracé par route, ses visites numérotées dans l'ordre de la séquence, et
 * l'emprise qui les contient toutes. Le tableau de chaque route reste l'alternative textuelle complète.
 */
export function donneesDeLaCarte(routes: readonly VueRoute[]): DonneesDeLaCarte {
  const dessinees = routes.map(dessiner);
  const reperes = routes.flatMap((route, indice) => route.etapes.map((etape, rang) => ({
    intervenant: route.intervenant,
    rang: rang + 1,
    couleur: couleurDeLaRoute(indice),
    position: [etape.longitude, etape.latitude] as Position,
  })));
  const departsEtVisites = routes.flatMap((route) => [[route.departLongitude, route.departLatitude] as Position,
    ...route.etapes.map((etape): Position => [etape.longitude, etape.latitude])]);
  return { routes: dessinees, reperes, emprise: emprise([...departsEtVisites, ...dessinees.flatMap((route) => route.trace)]) };
}

export function couleurDeLaRoute(indice: number): string {
  return COULEURS_DES_ROUTES[indice % COULEURS_DES_ROUTES.length];
}

export function motifDeLaRoute(indice: number): readonly number[] {
  return MOTIFS_DES_ROUTES[indice % MOTIFS_DES_ROUTES.length];
}

function dessiner(route: VueRoute, indice: number): RouteDessinee {
  const depart: Position = [route.departLongitude, route.departLatitude];
  const visites = route.etapes.map((etape): Position => [etape.longitude, etape.latitude]);
  const surLeReseau = route.trace ? decoderLaPolyligne(route.trace) : null;
  const trace = surLeReseau && surLeReseau.length >= 2 ? surLeReseau : null;
  return {
    intervenant: route.intervenant,
    couleur: couleurDeLaRoute(indice),
    motif: motifDeLaRoute(indice),
    trace: trace ?? [depart, ...visites, depart],
    surLeReseau: trace !== null,
    depart,
    visites: route.etapes.length,
    distanceKm: route.distanceKm,
    trajetMinutes: route.trajetMinutes,
  };
}

function emprise(points: readonly Position[]): readonly [Position, Position] | null {
  if (points.length === 0) {
    return null;
  }
  const longitudes = points.map(([longitude]) => longitude);
  const latitudes = points.map(([, latitude]) => latitude);
  return [[Math.min(...longitudes), Math.min(...latitudes)], [Math.max(...longitudes), Math.max(...latitudes)]];
}

/** Rapport de contraste WCAG entre deux couleurs « #rrggbb ». */
export function rapportDeContraste(premiere: string, seconde: string): number {
  const [claire, foncee] = [luminance(premiere), luminance(seconde)].sort((a, b) => b - a);
  return (claire + 0.05) / (foncee + 0.05);
}

function luminance(couleur: string): number {
  const canaux = [1, 3, 5].map((debut) => Number.parseInt(couleur.slice(debut, debut + 2), 16) / 255)
    .map((canal) => (canal <= 0.03928 ? canal / 12.92 : ((canal + 0.055) / 1.055) ** 2.4));
  return 0.2126 * canaux[0] + 0.7152 * canaux[1] + 0.0722 * canaux[2];
}
