import { PaquetDeTournee, TrajetDeTournee, VisiteDeTournee } from './contrats';

/**
 * La carte de la tournée (critère 6.4, ADR-0104), sans React Native : ce qu'elle montre — le chemin planifié par les
 * rues, le départ, les visites numérotées dans l'ordre de la route — et quand elle ne le montre pas. La liste des
 * visites reste l'alternative complète : la carte ne dit rien qu'elle ne dise déjà.
 *
 * <p>Le fond de carte est l'archive PMTiles hébergée avec la plateforme (ADR-0097) : aucune tuile, police ni icône
 * d'un service tiers. Les noms des voies s'écrivent avec les glyphes déposés à côté de l'archive (ADR-0124); les
 * numéros des visites sont des vues posées par-dessus.
 */

/** Longitude puis latitude, dans l'ordre de GeoJSON et de MapLibre. */
export type Position = readonly [number, number];

/** Couleur du tracé : 3:1 au moins contre le fond, les voies et leur bordure (WCAG 1.4.11), vérifié par calcul. */
export const COULEUR_DU_TRACE = '#0b5cad';
/** Fond de carte et voies, clairs quel que soit le thème de l'appareil, comme sur la carte web. */
export const COULEUR_DU_FOND = '#f5f7fa';
export const COULEUR_DES_VOIES = '#ffffff';
export const BORDURE_DES_VOIES = '#d3d9e0';
/** Pastille d'une visite : chiffre blanc sur le bleu du tracé. */
export const TEXTE_DU_REPERE = '#ffffff';

export interface RepereDeVisite {
  readonly occurrence: string;
  readonly rang: number;
  readonly position: Position;
  /** Ce qu'un lecteur d'écran dirait de la pastille, s'il la lisait : rang, heure et service de la visite. */
  readonly description: string;
}

export interface DonneesDeLaCarte {
  readonly depart: Position;
  /** Le chemin par les rues; à défaut, départ, visites dans l'ordre et retour, en segments droits. */
  readonly ligne: readonly Position[];
  readonly surLeReseau: boolean;
  readonly reperes: readonly RepereDeVisite[];
  /** Ouest, sud, est, nord : l'emprise qui contient le départ, les visites et le tracé. */
  readonly emprise: readonly [number, number, number, number];
}

export type RaisonSansCarte = 'sans-fond' | 'sans-trajet' | 'autre-jour' | 'hors-ligne';

export type EtatDeLaCarte =
  | { readonly montree: true; readonly donnees: DonneesDeLaCarte; readonly archive: string }
  | { readonly montree: false; readonly raison: RaisonSansCarte };

export interface Circonstances {
  readonly paquet: PaquetDeTournee;
  /** Jour local de l'appareil, « 2026-11-20 ». */
  readonly aujourdHui: string;
  readonly enLigne: boolean;
  /** Adresse de l'archive du fond de carte; `null` si aucun fond n'est configuré. */
  readonly archive: string | null;
}

/**
 * La carte se montre seulement avec un fond configuré, la route d'aujourd'hui et le réseau : les tuiles sont lues sur
 * le serveur. Hors ligne, la carte se retire proprement; la liste, gardée au coffre, demeure.
 */
export function etatDeLaCarte({ paquet, aujourdHui, enLigne, archive }: Circonstances): EtatDeLaCarte {
  const trajet = paquet.trajet ?? null;
  if (archive === null) {
    return { montree: false, raison: 'sans-fond' };
  }
  if (trajet === null || trajet.arrets.length === 0) {
    return { montree: false, raison: 'sans-trajet' };
  }
  if (trajet.jour !== aujourdHui) {
    return { montree: false, raison: 'autre-jour' };
  }
  if (!enLigne) {
    return { montree: false, raison: 'hors-ligne' };
  }
  return { montree: true, donnees: donneesDeLaCarte(trajet, paquet.visites), archive };
}

/** « 2026-11-20 » : le jour local de l'appareil, pour savoir si la route emportée est celle d'aujourd'hui. */
export function jourLocal(instant: Date): string {
  const deux = (nombre: number) => String(nombre).padStart(2, '0');
  return `${instant.getFullYear()}-${deux(instant.getMonth() + 1)}-${deux(instant.getDate())}`;
}

/** Le tracé, le départ et les visites numérotées d'un trajet; le libellé de chaque pastille vient de la liste. */
export function donneesDeLaCarte(trajet: TrajetDeTournee, visites: readonly VisiteDeTournee[]): DonneesDeLaCarte {
  const depart: Position = [trajet.departLongitude, trajet.departLatitude];
  const arrets = [...trajet.arrets].sort((a, b) => a.rang - b.rang);
  const positions = arrets.map((arret): Position => [arret.longitude, arret.latitude]);
  const decodee = trajet.trace ? decoderLaPolyligne(trajet.trace) : null;
  const surLeReseau = decodee !== null && decodee.length >= 2;
  const ligne = surLeReseau ? decodee : [depart, ...positions, depart];
  const reperes = arrets.map((arret, indice) => ({
    occurrence: arret.occurrence,
    rang: arret.rang,
    position: positions[indice]!,
    description: decrire(arret.rang, visites.find((visite) => visite.occurrence === arret.occurrence)),
  }));
  return { depart, ligne, surLeReseau, reperes, emprise: emprise([depart, ...positions, ...ligne]) };
}

function decrire(rang: number, visite: VisiteDeTournee | undefined): string {
  if (!visite) {
    return `Visite ${rang}`;
  }
  return `Visite ${rang}, ${visite.debut}${visite.service ? ` — ${visite.service}` : ''}`;
}

function emprise(points: readonly Position[]): readonly [number, number, number, number] {
  const longitudes = points.map(([longitude]) => longitude);
  const latitudes = points.map(([, latitude]) => latitude);
  return [Math.min(...longitudes), Math.min(...latitudes), Math.max(...longitudes), Math.max(...latitudes)];
}

const DECALAGE = 63;
const SUITE = 0x20;
const CINQ_BITS = 0x1f;

/**
 * Décode une polyligne encodée de précision 5 en positions longitude, latitude; `null` si elle est tronquée ou hors de
 * l'alphabet — la carte relie alors les visites en segments, plutôt que de dessiner un chemin faux.
 */
export function decoderLaPolyligne(polyligne: string): Position[] | null {
  const positions: Position[] = [];
  const curseur = { rang: 0 };
  let latitude = 0;
  let longitude = 0;
  while (curseur.rang < polyligne.length) {
    const ecartDeLatitude = lire(polyligne, curseur);
    const ecartDeLongitude = ecartDeLatitude === null ? null : lire(polyligne, curseur);
    if (ecartDeLatitude === null || ecartDeLongitude === null) {
      return null;
    }
    latitude += ecartDeLatitude;
    longitude += ecartDeLongitude;
    positions.push([longitude / 1e5, latitude / 1e5]);
  }
  return positions;
}

function lire(polyligne: string, curseur: { rang: number }): number | null {
  let resultat = 0;
  let facteur = 1;
  let morceau: number;
  do {
    if (curseur.rang >= polyligne.length) {
      return null;
    }
    morceau = polyligne.charCodeAt(curseur.rang++) - DECALAGE;
    if (morceau < 0 || morceau > DECALAGE) {
      return null;
    }
    // Multiplications plutôt que décalages : les opérateurs de bits de JavaScript tronquent à 32 bits.
    resultat += (morceau & CINQ_BITS) * facteur;
    facteur *= 32;
  } while (morceau >= SUITE);
  return resultat % 2 === 1 ? -(resultat + 1) / 2 : resultat / 2;
}

/**
 * L'adresse de l'archive du fond de carte : telle quelle si elle est absolue, sinon sur le serveur de l'application.
 * Vide : aucun fond n'est configuré, la carte ne s'affiche pas. Une adresse en clair n'est admise que vers l'appareil
 * de développement, comme pour l'API.
 */
export function adresseDuFondDeCarte(reglage: string | undefined, racine: string): string | null {
  const valeur = reglage?.trim() ?? '';
  if (valeur === '') {
    return null;
  }
  const adresse = /^https?:\/\//.test(valeur) ? valeur : `${racine}${valeur.startsWith('/') ? '' : '/'}${valeur}`;
  const enClair = adresse.startsWith('http://');
  const local = /^http:\/\/(localhost|127\.0\.0\.1|10\.0\.2\.2)(:\d+)?\//.test(adresse);
  return enClair && !local ? null : adresse;
}

/** Une couche du style, au format de la spécification MapLibre. */
export interface CoucheDuStyle {
  readonly id: string;
  readonly type: 'background' | 'line' | 'circle' | 'symbol';
  readonly source?: string;
  readonly 'source-layer'?: string;
  readonly minzoom?: number;
  readonly filter?: unknown;
  readonly layout?: Readonly<Record<string, unknown>>;
  readonly paint: Readonly<Record<string, unknown>>;
}

/** Le style complet : fond PMTiles, voies et leurs noms, tracé et départ — aucune planche d'icônes. */
export interface StyleDeLaCarte {
  readonly version: 8;
  readonly glyphs: string;
  readonly sources: Readonly<Record<string, unknown>>;
  readonly layers: readonly CoucheDuStyle[];
}

const LARGEURS: Readonly<Record<string, number>> = { autoroute: 5, principale: 4, collectrice: 3, locale: 2, service: 1 };

function largeurDesVoies(bordure: number): unknown {
  const parClasse = ['match', ['get', 'classe'],
    ...Object.entries(LARGEURS).flatMap(([classe, base]) => [classe, base + bordure]), 1];
  return ['interpolate', ['linear'], ['zoom'], 10, ['*', 0.5, parClasse], 16, ['*', 3, parClasse]];
}

/** Police des noms de voies, comme sur la carte web : glyphes de Noto Sans déposés à côté de l'archive (ADR-0124). */
export const POLICE_DES_NOMS = 'Noto Sans Regular';
/** Noms des voies : 4,5:1 au moins sur le fond, la voie et sa bordure (WCAG 1.4.3), vérifié par calcul. */
export const COULEUR_DES_NOMS = '#3b4654';

/** L'adresse des glyphes : le répertoire de l'archive, où le fond de carte les dépose avec elle. */
export function adresseDesGlyphes(archive: string): string {
  return `${archive.slice(0, archive.lastIndexOf('/') + 1)}glyphes/{fontstack}/{range}.pbf`;
}

/** Le style de la carte de la tournée, sur la même archive et avec les mêmes couleurs que la carte web. */
export function styleDeLaCarte(archive: string, donnees: DonneesDeLaCarte): StyleDeLaCarte {
  return {
    version: 8,
    glyphs: adresseDesGlyphes(archive),
    sources: {
      fond: { type: 'vector', url: `pmtiles://${archive}` },
      trace: { type: 'geojson', data: { type: 'Feature', properties: {},
        geometry: { type: 'LineString', coordinates: donnees.ligne.map((point) => [...point]) } } },
      depart: { type: 'geojson', data: { type: 'Feature', properties: {},
        geometry: { type: 'Point', coordinates: [...donnees.depart] } } },
    },
    layers: [
      { id: 'fond', type: 'background', paint: { 'background-color': COULEUR_DU_FOND } },
      { id: 'voies-bordure', type: 'line', source: 'fond', 'source-layer': 'voies',
        layout: { 'line-cap': 'round', 'line-join': 'round' },
        paint: { 'line-color': BORDURE_DES_VOIES, 'line-width': largeurDesVoies(1) } },
      { id: 'voies', type: 'line', source: 'fond', 'source-layer': 'voies',
        layout: { 'line-cap': 'round', 'line-join': 'round' },
        paint: { 'line-color': COULEUR_DES_VOIES, 'line-width': largeurDesVoies(0) } },
      { id: 'noms-des-voies', type: 'symbol', source: 'fond', 'source-layer': 'voies', minzoom: 12,
        filter: ['has', 'nom'],
        layout: { 'symbol-placement': 'line', 'text-field': ['get', 'nom'], 'text-font': [POLICE_DES_NOMS],
          'text-size': ['interpolate', ['linear'], ['zoom'], 12, 11, 16, 14], 'text-max-angle': 30,
          'symbol-spacing': 300 },
        paint: { 'text-color': COULEUR_DES_NOMS, 'text-halo-color': COULEUR_DES_VOIES, 'text-halo-width': 1.5 } },
      { id: 'trace', type: 'line', source: 'trace', layout: { 'line-cap': 'round', 'line-join': 'round' },
        paint: { 'line-color': COULEUR_DU_TRACE, 'line-width': 5,
          ...(donnees.surLeReseau ? {} : { 'line-dasharray': [2, 1.5] }) } },
      { id: 'depart', type: 'circle', source: 'depart',
        paint: { 'circle-radius': 9, 'circle-color': COULEUR_DES_VOIES, 'circle-stroke-color': COULEUR_DU_TRACE,
          'circle-stroke-width': 4 } },
    ],
  };
}

/** Rapport de contraste WCAG entre deux couleurs « #rrggbb ». */
export function rapportDeContraste(premiere: string, seconde: string): number {
  const [claire, foncee] = [luminance(premiere), luminance(seconde)].sort((a, b) => b - a) as [number, number];
  return (claire + 0.05) / (foncee + 0.05);
}

function luminance(couleur: string): number {
  const [r, v, b] = [1, 3, 5].map((debut) => Number.parseInt(couleur.slice(debut, debut + 2), 16) / 255)
    .map((canal) => (canal <= 0.03928 ? canal / 12.92 : ((canal + 0.055) / 1.055) ** 2.4)) as [number, number, number];
  return 0.2126 * r + 0.7152 * v + 0.0722 * b;
}
