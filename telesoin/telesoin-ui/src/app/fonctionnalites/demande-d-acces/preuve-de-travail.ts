/**
 * Le défi anti-robot de la demande d'accès au portail (US-650, ADR-0244) : une preuve de travail, sans casse-tête
 * visuel. Le serveur rend un défi et une difficulté; le navigateur cherche le plus petit nombre décimal `preuve` tel
 * que l'empreinte SHA-256 de `défi:preuve` commence par autant de bits nuls. Une personne n'a rien à voir, à lire ni
 * à entendre (WCAG 1.1.1, 3.3.8); un robot qui dépose en masse paie chaque dépôt en calcul.
 */

/** Ce que le serveur rend : le défi signé, et le nombre de bits nuls exigés en tête de l'empreinte. */
export interface Defi {
  readonly defi: string;
  readonly difficulte: number;
}

/** Une empreinte SHA-256, par la cryptographie du navigateur : rien de maison. */
export type Empreinte = (octets: Uint8Array) => Promise<ArrayBuffer>;

const SHA_256: Empreinte = (octets) => crypto.subtle.digest('SHA-256', octets as BufferSource);

/** Vrai si l'empreinte commence par `bits` bits nuls. */
export function commenceParDesZeros(empreinte: Uint8Array, bits: number): boolean {
  const octetsEntiers = Math.floor(bits / 8);
  for (let rang = 0; rang < octetsEntiers; rang++) {
    if (empreinte[rang] !== 0) return false;
  }
  const reste = bits % 8;
  return reste === 0 || empreinte[octetsEntiers] >> (8 - reste) === 0;
}

/**
 * Cherche la preuve du défi : le plus petit entier, écrit en décimal, qui convient. Une difficulté hors de 0 à 32 est
 * refusée plutôt que de faire tourner le navigateur sans fin.
 */
export async function resoudre(defi: Defi, empreinte: Empreinte = SHA_256): Promise<string> {
  if (!Number.isInteger(defi.difficulte) || defi.difficulte < 0 || defi.difficulte > 32) {
    throw new RangeError(`Difficulté hors bornes : ${defi.difficulte}`);
  }
  const encodeur = new TextEncoder();
  for (let essai = 0; ; essai++) {
    const preuve = String(essai);
    const octets = new Uint8Array(await empreinte(encodeur.encode(`${defi.defi}:${preuve}`)));
    if (commenceParDesZeros(octets, defi.difficulte)) {
      return preuve;
    }
  }
}
