import type { Position } from './donnees-de-la-carte';

const DECALAGE = 63;
const SUITE = 0x20;
const CINQ_BITS = 0x1f;
const FACTEUR = 1e5;

/**
 * Décode une polyligne encodée de précision 5 — le format dans lequel le serveur garde le tracé de chaque route
 * (ADR-0104) — en positions longitude, latitude. Rend `null` pour une polyligne tronquée ou hors de l'alphabet : la
 * carte relie alors les visites en segments, plutôt que de dessiner un chemin faux.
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
    positions.push([longitude / FACTEUR, latitude / FACTEUR]);
  }
  return positions;
}

function lire(polyligne: string, curseur: { rang: number }): number | null {
  let resultat = 0;
  let decalage = 1;
  let morceau: number;
  do {
    if (curseur.rang >= polyligne.length) {
      return null;
    }
    morceau = polyligne.charCodeAt(curseur.rang++) - DECALAGE;
    if (morceau < 0 || morceau > DECALAGE) {
      return null;
    }
    // Multiplications plutôt que décalages de bits : un entier JavaScript ne garde que 32 bits sous les opérateurs.
    resultat += (morceau & CINQ_BITS) * decalage;
    decalage *= 32;
  } while (morceau >= SUITE);
  return resultat % 2 === 1 ? -(resultat + 1) / 2 : resultat / 2;
}
