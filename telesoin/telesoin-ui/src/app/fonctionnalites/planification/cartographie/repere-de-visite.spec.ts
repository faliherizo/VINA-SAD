import { DENSITE_DES_REPERES, ImageDeRepere, imageDuDepart, imageDuRepere } from './repere-de-visite';

/** Images des repères (ADR-0097) : le numéro dit la séquence, la couleur dit la route. */
describe('Repères de la carte des routes', () => {
  const pixel = (image: ImageDeRepere, x: number, y: number) => Array.from(image.data.slice((y * image.width + x) * 4, (y * image.width + x) * 4 + 4));
  const pixels = (image: ImageDeRepere) => Array.from({ length: image.width * image.height }, (_, i) => pixel(image, i % image.width, Math.floor(i / image.width)));
  const sombre = (rgba: number[]) => rgba[3] > 200 && rgba[0] < 80 && rgba[1] < 80 && rgba[2] < 80;

  it('dessine un disque blanc cerclé de la couleur de la route, à la densité annoncée', () => {
    const image = imageDuRepere(3, '#0b5cad', document);

    expect(image.width).toBe(26 * DENSITE_DES_REPERES);
    expect(image.height).toBe(26 * DENSITE_DES_REPERES);
    expect(pixel(image, 0, 0)[3]).toBe(0);
    expect(pixel(image, 26, 4 * DENSITE_DES_REPERES)).toEqual([11, 92, 173, 255]);
    expect(pixel(image, 14, 26)).toEqual([255, 255, 255, 255]);
  });

  it('écrit le rang en texte foncé, y compris au-delà de neuf visites', () => {
    expect(pixels(imageDuRepere(4, '#0b5cad', document)).some(sombre)).toBeTrue();
    expect(pixels(imageDuRepere(12, '#0b5cad', document)).some(sombre)).toBeTrue();
  });

  it('dessine le départ en carré plein de la couleur de la route', () => {
    const image = imageDuDepart('#a2410e', document);

    expect(pixel(image, 26, 26)).toEqual([162, 65, 14, 255]);
    expect(pixel(image, 2, 2)[3]).toBe(0);
  });

  it('refuse de produire un repère quand le dessin 2D est indisponible', () => {
    const sansDessin = { createElement: () => ({ getContext: () => null }) } as unknown as Document;

    expect(() => imageDuRepere(1, '#0b5cad', sansDessin)).toThrowError(/Dessin 2D indisponible/);
  });
});
