import { decoderLaPolyligne } from './polyligne';

/** La polyligne encodée de précision 5 que le serveur garde pour chaque route (ADR-0104). */
describe('Polyligne encodée', () => {
  it('décode l’exemple de référence du format en longitude, latitude', () => {
    const positions = decoderLaPolyligne('_p~iF~ps|U_ulLnnqC_mqNvxq`@');

    expect(positions).toEqual([[-120.2, 38.5], [-120.95, 40.7], [-126.453, 43.252]]);
  });

  it('décode un écart d’un bout à l’autre de l’antiméridien, et rien en rien', () => {
    const positions = decoderLaPolyligne('?ohqia@?~qctcA');
    expect(positions).toEqual([[179.99, 0], [-179.99, 0]]);
    expect(decoderLaPolyligne('')).toEqual([]);
  });

  it('refuse une polyligne tronquée ou hors de l’alphabet, plutôt que de dessiner un chemin faux', () => {
    expect(decoderLaPolyligne('_p~iF')).toBeNull();
    expect(decoderLaPolyligne('_p~')).toBeNull();
    expect(decoderLaPolyligne('ab cd')).toBeNull();
    expect(decoderLaPolyligne('ab\u007fcd')).toBeNull();
  });
});
