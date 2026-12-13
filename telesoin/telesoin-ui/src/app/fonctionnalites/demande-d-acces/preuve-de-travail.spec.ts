import { commenceParDesZeros, resoudre } from './preuve-de-travail';

/** US-650 — le défi anti-robot : une preuve de travail, sans rien à voir ni à entendre. */
describe('Preuve de travail de la demande d’accès', () => {
  it('compte les bits nuls en tête, octet entier puis reste', () => {
    expect(commenceParDesZeros(new Uint8Array([0, 0x0f, 0xff]), 12)).toBeTrue();
    expect(commenceParDesZeros(new Uint8Array([0, 0x10, 0xff]), 12)).toBeFalse();
    expect(commenceParDesZeros(new Uint8Array([1, 0, 0]), 8)).toBeFalse();
    expect(commenceParDesZeros(new Uint8Array([0, 0, 0xff]), 16)).toBeTrue();
    expect(commenceParDesZeros(new Uint8Array([0xff]), 0)).toBeTrue();
  });

  it('rend le plus petit nombre décimal qui convient, d’après l’empreinte donnée', async () => {
    const recus: string[] = [];
    const empreinte = async (octets: Uint8Array) => {
      const texte = new TextDecoder().decode(octets);
      recus.push(texte);
      return new Uint8Array([texte.endsWith(':3') ? 0 : 0xff, 0]).buffer;
    };
    expect(await resoudre({ defi: 'abc', difficulte: 8 }, empreinte)).toBe('3');
    expect(recus).toEqual(['abc:0', 'abc:1', 'abc:2', 'abc:3']);
  });

  it('résout un vrai défi par SHA-256, vérifiable de nouveau', async () => {
    const preuve = await resoudre({ defi: 'defi-d-essai', difficulte: 6 });
    const empreinte = new Uint8Array(
      await crypto.subtle.digest('SHA-256', new TextEncoder().encode(`defi-d-essai:${preuve}`)),
    );
    expect(commenceParDesZeros(empreinte, 6)).toBeTrue();
  });

  it('refuse une difficulté hors bornes plutôt que de calculer sans fin', async () => {
    await expectAsync(resoudre({ defi: 'x', difficulte: 33 })).toBeRejectedWithError(RangeError);
    await expectAsync(resoudre({ defi: 'x', difficulte: -1 })).toBeRejectedWithError(RangeError);
    await expectAsync(resoudre({ defi: 'x', difficulte: 1.5 })).toBeRejectedWithError(RangeError);
  });
});
