/**
 * Une réponse telle que l'API l'envoie : `default-property-inclusion: non_null` tait les champs nuls. Un jeu d'essai
 * qui écrit `null` décrit une réponse que l'écran ne recevra jamais, et laisse passer un `=== null` toujours faux.
 */
export function commeLApi<T>(valeur: T): T {
  return JSON.parse(JSON.stringify(valeur, (_, contenu: unknown) => contenu ?? undefined)) as T;
}

describe('Réponses de l’API dans les essais', () => {
  it('taisent les champs nuls, à toute profondeur, et gardent zéro, faux et le vide', () => {
    expect(commeLApi({ a: null, b: { c: null, d: 0 }, e: [{ f: null, g: false }], h: '' }) as object)
      .toEqual({ b: { d: 0 }, e: [{ g: false }], h: '' });
  });
});
