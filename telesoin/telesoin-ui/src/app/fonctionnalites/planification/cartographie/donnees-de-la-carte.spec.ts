import type { VueRoute } from '../routes';
import {
  BORDURE_DES_VOIES, COULEURS_DES_ROUTES, COULEUR_DES_VOIES, COULEUR_DU_FOND, MOTIFS_DES_ROUTES, couleurDeLaRoute,
  donneesDeLaCarte, motifDeLaRoute, rapportDeContraste,
} from './donnees-de-la-carte';

/** Ce que la carte montre d'un plan (critère 6.3, ADR-0097) : tracés, séquence, emprise, couleurs contrastées. */
describe('Données de la carte des routes', () => {
  const etape = (occurrence: string, latitude: number, longitude: number) => ({
    occurrence, lieu: occurrence, arrivee: '2026-11-24T14:00:00Z', depart: '2026-11-24T14:30:00Z', trajetMinutes: 5,
    distanceKm: 1.5, latitude, longitude,
  });
  const route = (intervenant: string, etapes: VueRoute['etapes']): VueRoute => ({
    intervenant, departLatitude: 48.45, departLongitude: -68.52, etapes, distanceKm: 6.4, trajetMinutes: 18,
  });

  it('trace chaque route du départ au départ, en passant par ses visites dans l’ordre de la séquence', () => {
    const donnees = donneesDeLaCarte([route('inf.a', [etape('o-1', 48.43, -68.54), etape('o-2', 48.44, -68.51)])]);

    expect(donnees.routes[0].trace).toEqual([[-68.52, 48.45], [-68.54, 48.43], [-68.51, 48.44], [-68.52, 48.45]]);
    expect(donnees.routes[0].depart).toEqual([-68.52, 48.45]);
    expect(donnees.routes[0]).toEqual(jasmine.objectContaining({ intervenant: 'inf.a', visites: 2, distanceKm: 6.4,
      trajetMinutes: 18, couleur: COULEURS_DES_ROUTES[0], motif: [], surLeReseau: false }));
    expect(donnees.reperes.map((repere) => [repere.rang, repere.position])).toEqual([[1, [-68.54, 48.43]], [2, [-68.51, 48.44]]]);
  });

  it('dessine le chemin gardé avec le plan quand la route en a un, et cadre la carte sur lui (ADR-0104)', () => {
    // Départ (48.45, -68.52), un détour par (48.40, -68.60), la visite (48.43, -68.54), retour au départ.
    const parLesRues = { ...route('inf.a', [etape('o-1', 48.43, -68.54)]), trace: 'o{ufH~xeaLnwH~rNozD_vJ_|B_|B' };

    const donnees = donneesDeLaCarte([parLesRues]);

    expect(donnees.routes[0].surLeReseau).toBeTrue();
    expect(donnees.routes[0].trace).toEqual([[-68.52, 48.45], [-68.6, 48.4], [-68.54, 48.43], [-68.52, 48.45]]);
    expect(donnees.reperes.map((repere) => repere.position)).toEqual([[-68.54, 48.43]]);
    expect(donnees.emprise).toEqual([[-68.6, 48.4], [-68.52, 48.45]]);
  });

  it('relie les visites en segments droits quand le tracé est absent, illisible ou d’un seul point', () => {
    for (const trace of [null, undefined, '', '_p~iF', '_p~iF~ps|U']) {
      const donnees = donneesDeLaCarte([{ ...route('inf.a', [etape('o-1', 48.43, -68.54)]), trace }]);
      expect(donnees.routes[0].surLeReseau).withContext(String(trace)).toBeFalse();
      expect(donnees.routes[0].trace).toEqual([[-68.52, 48.45], [-68.54, 48.43], [-68.52, 48.45]]);
    }
  });

  it('donne à chaque route sa couleur et son motif de trait, et numérote ses visites à partir de 1', () => {
    const donnees = donneesDeLaCarte([route('inf.a', [etape('o-1', 48.43, -68.54)]), route('inf.b', [etape('o-2', 48.47, -68.5)])]);

    expect(donnees.routes.map((r) => r.couleur)).toEqual([COULEURS_DES_ROUTES[0], COULEURS_DES_ROUTES[1]]);
    expect(donnees.routes[1].motif).toEqual(MOTIFS_DES_ROUTES[1]);
    expect(donnees.reperes.map((r) => [r.intervenant, r.rang, r.couleur]))
      .toEqual([['inf.a', 1, COULEURS_DES_ROUTES[0]], ['inf.b', 1, COULEURS_DES_ROUTES[1]]]);
  });

  it('cadre la carte sur tous les départs et toutes les visites', () => {
    const donnees = donneesDeLaCarte([route('inf.a', [etape('o-1', 48.43, -68.54)]), route('inf.b', [etape('o-2', 48.47, -68.5)])]);

    expect(donnees.emprise).toEqual([[-68.54, 48.43], [-68.5, 48.47]]);
  });

  it('n’a aucune emprise quand le plan n’a aucune route', () => {
    expect(donneesDeLaCarte([])).toEqual({ routes: [], reperes: [], emprise: null });
  });

  it('reprend les couleurs et les motifs au début au-delà de la cinquième route', () => {
    expect(couleurDeLaRoute(5)).toBe(COULEURS_DES_ROUTES[0]);
    expect(couleurDeLaRoute(7)).toBe(COULEURS_DES_ROUTES[2]);
    expect(motifDeLaRoute(6)).toEqual(MOTIFS_DES_ROUTES[1]);
  });

  it('distingue chaque route par son motif, pas seulement par sa couleur (WCAG 1.4.1)', () => {
    const motifs = MOTIFS_DES_ROUTES.map((motif) => motif.join(','));
    expect(new Set(motifs).size).toBe(COULEURS_DES_ROUTES.length);
  });

  it('fait contraster chaque route à 3:1 au moins avec le fond, les voies et leur bordure (WCAG 1.4.11)', () => {
    for (const couleur of COULEURS_DES_ROUTES) {
      for (const surface of [COULEUR_DU_FOND, COULEUR_DES_VOIES, BORDURE_DES_VOIES]) {
        expect(rapportDeContraste(couleur, surface)).withContext(`${couleur} sur ${surface}`).toBeGreaterThanOrEqual(3);
      }
    }
  });

  it('calcule le rapport de contraste WCAG, dans un sens comme dans l’autre', () => {
    expect(rapportDeContraste('#000000', '#ffffff')).toBeCloseTo(21, 5);
    expect(rapportDeContraste('#ffffff', '#000000')).toBeCloseTo(21, 5);
    expect(rapportDeContraste('#777777', '#777777')).toBeCloseTo(1, 5);
    expect(rapportDeContraste('#0b5cad', '#f5f7fa')).toBeCloseTo(6.21, 2);
  });
});
