import { BORDURE_DES_VOIES, COULEUR_DES_VOIES, COULEUR_DU_FOND } from './donnees-de-la-carte';
import { styleDuFondDeCarte } from './style-du-fond-de-carte';

/** Style du fond de carte (ADR-0097) : l'archive configurée, et aucune autre ressource. */
describe('Style du fond de carte', () => {
  const style = styleDuFondDeCarte('https://tuiles.exemple.ca/rimouski.pmtiles');

  it('lit les tuiles dans l’archive PMTiles configurée, par le protocole « pmtiles »', () => {
    expect(style.sources).toEqual({ fond: { type: 'vector', url: 'pmtiles://https://tuiles.exemple.ca/rimouski.pmtiles' } });
  });

  it('ne demande ni police, ni planche d’icônes, ni autre adresse que celle de l’archive', () => {
    expect(style.glyphs).toBeUndefined();
    expect(style.sprite).toBeUndefined();
    const adresses = JSON.stringify(style).match(/https?:\/\/[^"]+/g);
    expect(adresses).toEqual(['https://tuiles.exemple.ca/rimouski.pmtiles']);
  });

  it('peint le fond clair, puis les voies sur leur bordure', () => {
    const peinture = (id: string) => style.layers.find((couche) => couche.id === id) as unknown as { paint: Record<string, unknown> };
    expect(style.layers.map((couche) => couche.id)).toEqual(['fond', 'voies-bordure', 'voies']);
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
