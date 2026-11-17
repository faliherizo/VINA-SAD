/**
 * Fabrique un numéro d'assurance maladie valide, chiffre de contrôle compris.
 *
 * <p>Les scénarios de démonstration tiraient jusqu'ici d'une réserve de douze numéros écrits à la
 * main. Chaque exécution en consommait un, et la treizième échouait sur « tous les numéros de la
 * réserve sont déjà inscrits » — un échec qui ne dit rien du produit, seulement du jeu d'essai.
 *
 * <p>L'algorithme est celui du domaine, réécrit ici en quelques lignes pour une raison précise :
 * importer la classe Angular depuis un scénario entraînait tout le cadre applicatif dans le
 * processus d'essai. Deux implantations d'une même règle sont un risque de divergence — celui-ci
 * est borné par un essai qui les compare, et par le serveur lui-même, qui refuse un numéro invalide
 * et fait donc échouer le scénario si cette fabrique se trompe.
 */

const CODES: Readonly<Record<string, number>> = Object.fromEntries([
  ...'ABCDEFGHI'.split('').map((lettre, rang) => [lettre, 193 + rang] as const),
  ...'JKLMNOPQR'.split('').map((lettre, rang) => [lettre, 209 + rang] as const),
  ...'STUVWXYZ'.split('').map((lettre, rang) => [lettre, 226 + rang] as const),
  ...Array.from({ length: 10 }, (_, chiffre) => [String(chiffre), 240 + chiffre] as const),
]);

const POIDS_DU_NOM = [1, 3, 7, 9];
const POIDS_DE_L_ANNEE = [1, 7, 1, 3];

/**
 * Compose un numéro à partir d'une identité.
 *
 * <p>Le mois est décalé de cinquante pour une femme : c'est ainsi que le sexe est encodé, et c'est
 * de là que le domaine le lit lorsqu'il transmet un profil à l'aide à l'interprétation.
 */
export function fabriquerUnNumero(options: {
  readonly racine: string;
  readonly annee: number;
  readonly mois: number;
  readonly jour: number;
  readonly feminin: boolean;
  readonly jumeau?: string;
}): string {
  const racine = options.racine.toUpperCase().padEnd(4, 'X').slice(0, 4);
  const jumeau = options.jumeau ?? '1';
  const moisEncode = options.feminin ? options.mois + 50 : options.mois;

  const annee = String(options.annee);
  const mois = String(options.mois).padStart(2, '0');
  const jour = String(options.jour).padStart(2, '0');

  let total = 0;
  racine.split('').forEach((lettre, rang) => {
    total += (CODES[lettre] ?? 0) * POIDS_DU_NOM[rang];
  });
  annee.split('').forEach((chiffre, rang) => {
    total += (CODES[chiffre] ?? 0) * POIDS_DE_L_ANNEE[rang];
  });
  total += (CODES[options.feminin ? 'F' : 'M'] ?? 0) * 4;
  total += (CODES[mois[0]] ?? 0) * 5 + (CODES[mois[1]] ?? 0) * 7;
  total += (CODES[jour[0]] ?? 0) * 6 + (CODES[jour[1]] ?? 0) * 9;
  total += (CODES[jumeau] ?? 0) * 1;

  const controle = Math.abs(total) % 10;
  return `${racine}${String(options.annee).slice(2)}${String(moisEncode).padStart(2, '0')}`
    + `${jour}${jumeau}${controle}`;
}

/**
 * Le numéro est-il recevable ?
 *
 * <p>Reprend la règle du domaine, y compris sa particularité : le chiffre de contrôle est accepté
 * s'il correspond au vingtième <em>ou</em> au dix-neuvième siècle. Deux chiffres seulement codent
 * l'année, et une personne née en 1899 comme une née en 1999 portent « 99 ».
 */
export function estRecevable(numero: string): boolean {
  if (!/^[A-Z]{4}\d{8}$/.test(numero)) {
    return false;
  }
  const anneeCourte = Number.parseInt(numero.slice(4, 6), 10);
  const moisEncode = Number.parseInt(numero.slice(6, 8), 10);
  const feminin = moisEncode > 50;
  const mois = feminin ? moisEncode - 50 : moisEncode;
  const jour = Number.parseInt(numero.slice(8, 10), 10);
  if (mois < 1 || mois > 12 || jour < 1 || jour > 31) {
    return false;
  }

  return [1900 + anneeCourte, 1800 + anneeCourte].some(
    (annee) =>
      fabriquerUnNumero({
        racine: numero.slice(0, 4),
        annee,
        mois,
        jour,
        feminin,
        jumeau: numero.charAt(10),
      }).slice(-1) === numero.slice(-1),
  );
}

/**
 * Un numéro qui n'a jamais servi, dérivé de l'instant courant.
 *
 * <p>Deux exécutions rapprochées produisent des racines différentes parce que l'horodatage est
 * encodé dans les lettres : c'est ce qui permet de rejouer la démonstration autant de fois qu'on
 * veut sans vider une réserve.
 */
export function numeroInedit(): string {
  const empreinte = Date.now().toString(36).toUpperCase().replace(/[^A-Z]/g, '');
  const racine = (empreinte + 'XXXX').slice(-4);
  const maintenant = new Date();
  return fabriquerUnNumero({
    racine,
    // Une année de naissance plausible pour une personne suivie à domicile.
    annee: 1940 + (maintenant.getSeconds() % 40),
    mois: 1 + (maintenant.getMinutes() % 12),
    jour: 1 + (maintenant.getHours() % 28),
    feminin: maintenant.getMilliseconds() % 2 === 0,
  });
}
