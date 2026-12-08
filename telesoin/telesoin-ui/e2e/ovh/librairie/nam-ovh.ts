/**
 * Numéros d'assurance maladie fictifs mais valides (clé de contrôle de la RAMQ, même calcul que `partage/nam.ts`),
 * propres à une exécution : la campagne crée des fiches sans jamais heurter celles d'une exécution précédente.
 */

const CODES: ReadonlyMap<string, number> = new Map([
  ...'ABCDEFGHI'.split('').map((lettre, rang): [string, number] => [lettre, 193 + rang]),
  ...'JKLMNOPQR'.split('').map((lettre, rang): [string, number] => [lettre, 209 + rang]),
  ...'STUVWXYZ'.split('').map((lettre, rang): [string, number] => [lettre, 226 + rang]),
  ...'0123456789'.split('').map((chiffre, rang): [string, number] => [chiffre, 240 + rang]),
]);

function cle(lettres: string, annee: number, feminin: boolean, mois: number, jour: number, rang: string): number {
  const a = String(annee);
  const m = String(mois).padStart(2, '0');
  const j = String(jour).padStart(2, '0');
  const poids: readonly [string, number][] = [
    [lettres[0]!, 1], [lettres[1]!, 3], [lettres[2]!, 7], [lettres[3]!, 9],
    [a[0]!, 1], [a[1]!, 7], [a[2]!, 1], [a[3]!, 3], [feminin ? 'F' : 'M', 4],
    [m[0]!, 5], [m[1]!, 7], [j[0]!, 6], [j[1]!, 9], [rang, 1],
  ];
  return poids.reduce((total, [caractere, ponderation]) => total + (CODES.get(caractere) ?? 0) * ponderation, 0) % 10;
}

/** Une personne fictive : NAM valide, date de naissance assortie, tirées de l'exécution et d'un rang. */
export interface PersonneFictive {
  readonly nam: string;
  readonly dateDeNaissance: string;
}

export function personneFictive(execution: string, rang: number, lettres = 'LAVR'): PersonneFictive {
  const graine = [...`${execution}-${rang}`].reduce((total, caractere) => (total * 31 + caractere.charCodeAt(0)) % 1_000_003, 7);
  const annee = 1930 + (graine % 40);
  const mois = 1 + (graine % 12);
  const jour = 1 + (Math.floor(graine / 12) % 28);
  const ordre = String(1 + (Math.floor(graine / 336) % 8));
  const nam = `${lettres}${String(annee).slice(2)}${String(mois + 50).padStart(2, '0')}${String(jour).padStart(2, '0')}${ordre}`;
  return {
    nam: `${nam}${cle(lettres, annee, true, mois, jour, ordre)}`,
    dateDeNaissance: `${annee}-${String(mois).padStart(2, '0')}-${String(jour).padStart(2, '0')}`,
  };
}

/** Le même NAM avec une clé fausse : refusé par l'écran comme par le serveur. */
export function namACleFausse(nam: string): string {
  return `${nam.slice(0, 11)}${(Number(nam[11]) + 1) % 10}`;
}
