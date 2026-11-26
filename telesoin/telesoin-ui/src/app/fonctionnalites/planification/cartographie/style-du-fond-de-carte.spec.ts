import {
  BORDURE_DES_VOIES,
  COULEUR_DES_NOMS,
  COULEUR_DES_VOIES,
  COULEUR_DU_FOND,
  rapportDeContraste,
} from './donnees-de-la-carte';
import { POLICE_DES_NOMS, adresseDesGlyphes, styleDuFondDeCarte } from './style-du-fond-de-carte';

/** Style du fond de carte (ADR-0097) : l'archive configurée, ses glyphes à côté d'elle (ADR-0124), et rien d'autre. */
describe('Style du fond de carte', () => {
  const style = styleDuFondDeCarte('https://tuiles.exemple.ca/rimouski.pmtiles');

  it('lit les tuiles dans l’archive PMTiles configurée, par le protocole « pmtiles »', () => {
    expect(style.sources).toEqual({ fond: { type: 'vector', url: 'pmtiles://https://tuiles.exemple.ca/rimouski.pmtiles' } });
  });

  it('lit les glyphes des noms de voies dans le répertoire de l’archive, sans autre adresse ni planche d’icônes', () => {
    expect(style.glyphs).toBe('https://tuiles.exemple.ca/glyphes/{fontstack}/{range}.pbf');
    expect(style.sprite).toBeUndefined();
    const adresses = JSON.stringify(style).match(/https?:\/\/[^"]+/g);
    expect(adresses).toEqual(['https://tuiles.exemple.ca/glyphes/{fontstack}/{range}.pbf',
      'https://tuiles.exemple.ca/rimouski.pmtiles']);
  });

  it('place les glyphes à côté de l’archive, quelle que soit la profondeur de son adresse', () => {
    expect(adresseDesGlyphes('http://localhost:4200/tuiles/rimouski.pmtiles'))
      .toBe('http://localhost:4200/tuiles/glyphes/{fontstack}/{range}.pbf');
    expect(adresseDesGlyphes('https://cdn.exemple.ca/a/b/fond.pmtiles')).toBe('https://cdn.exemple.ca/a/b/glyphes/{fontstack}/{range}.pbf');
  });

  it('écrit le nom de chaque voie nommée le long de son tracé, dans la police hébergée, à partir du zoom 12', () => {
    const noms = style.layers.find((couche) => couche.id === 'noms-des-voies') as unknown as {
      type: string; minzoom: number; filter: unknown; 'source-layer': string;
      layout: Record<string, unknown>; paint: Record<string, unknown>;
    };
    expect(noms.type).toBe('symbol');
    expect(noms['source-layer']).toBe('voies');
    expect(noms.minzoom).toBe(12);
    expect(noms.filter).toEqual(['has', 'nom']);
    expect(noms.layout['symbol-placement']).toBe('line');
    expect(noms.layout['text-field']).toEqual(['get', 'nom']);
    expect(noms.layout['text-font']).toEqual([POLICE_DES_NOMS]);
    expect(noms.paint['text-color']).toBe(COULEUR_DES_NOMS);
    expect(noms.paint['text-halo-color']).toBe(COULEUR_DES_VOIES);
  });

  it('fait lire les noms à 4,5:1 au moins sur le fond, la voie et sa bordure (WCAG 1.4.3)', () => {
    for (const surface of [COULEUR_DU_FOND, COULEUR_DES_VOIES, BORDURE_DES_VOIES]) {
      expect(rapportDeContraste(COULEUR_DES_NOMS, surface)).withContext(surface).toBeGreaterThanOrEqual(4.5);
    }
  });

  it('peint le fond clair, puis les voies sur leur bordure, puis leurs noms par-dessus', () => {
    const peinture = (id: string) => style.layers.find((couche) => couche.id === id) as unknown as { paint: Record<string, unknown> };
    expect(style.layers.map((couche) => couche.id)).toEqual(['fond', 'voies-bordure', 'voies', 'noms-des-voies']);
    expect(peinture('fond').paint['background-color']).toBe(COULEUR_DU_FOND);
    expect(peinture('voies-bordure').paint['line-color']).toBe(BORDURE_DES_VOIES);
    expect(peinture('voies').paint['line-color']).toBe(COULEUR_DES_VOIES);
  });

  it('élargit la bordure d’un pixel de plus que la voie, classe par classe, au sommet d’une interpolation sur le zoom', () => {
    const largeur = (id: string) => (style.layers.find((couche) => couche.id === id) as unknown as
      { paint: { 'line-width': unknown[] } }).paint['line-width'];
    expect(largeur('voies')[0]).toBe('interpolate');
    expect(largeur('voies')[2]).toEqual(['zoom']);
    expect(JSON.stringify(largeur('voies'))).toContain('"autoroute",5');
    expect(JSON.stringify(largeur('voies-bordure'))).toContain('"autoroute",6');
  });
});
