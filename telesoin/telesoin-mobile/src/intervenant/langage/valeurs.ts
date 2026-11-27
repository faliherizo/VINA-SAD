/**
 * Valeurs du langage d'expressions des formulaires, sur l'appareil (critère 6.8, ADR-0140) — la traduction de
 * `domain/questionnaire/expression/Valeur`, `Formatage` et des lectures de `Fonctions` et `Question` côté serveur.
 *
 * Six natures : nombre (double IEEE 754, le même des deux côtés), texte, booléen, jour (jours depuis le 1970-01-01),
 * liste et « nul ». Le nul est « inconnu » et se propage : rien ici ne lève d'exception en cours de saisie.
 */

export type Valeur =
  | { readonly nature: 'nombre'; readonly valeur: number }
  | { readonly nature: 'texte'; readonly valeur: string }
  | { readonly nature: 'booleen'; readonly valeur: boolean }
  | { readonly nature: 'jour'; readonly valeur: number }
  | { readonly nature: 'liste'; readonly elements: readonly Valeur[] }
  | { readonly nature: 'nul' };

export const NUL: Valeur = { nature: 'nul' };
export const VRAI: Valeur = { nature: 'booleen', valeur: true };
export const FAUX: Valeur = { nature: 'booleen', valeur: false };

/** Plus grande valeur absolue admise : au-delà, un calcul clinique n'a plus de sens. */
const BORNE = 1e15;
const MILLIONIEME = 1e6;
const SANS_ARRONDI_D_ECRITURE = 1e9;

/** Nombre borné : l'infini, le non-nombre et l'excès deviennent « inconnu »; le zéro négatif devient zéro. */
export function nombre(valeur: number): Valeur {
  if (Number.isNaN(valeur) || Math.abs(valeur) > BORNE) {
    return NUL;
  }
  return { nature: 'nombre', valeur: valeur === 0 ? 0 : valeur };
}

export function booleen(valeur: boolean): Valeur {
  return valeur ? VRAI : FAUX;
}

export function texte(valeur: string): Valeur {
  return { nature: 'texte', valeur };
}

export function liste(elements: readonly Valeur[]): Valeur {
  return { nature: 'liste', elements };
}

/* --------------------------------------------------------------- Blancs, à la manière de Java */

/** Les blancs de `Character.isWhitespace` en Java — l'espace insécable n'en est pas, contrairement à `\s`. */
const BLANCS_JAVA: ReadonlySet<number> = new Set([
  9, 10, 11, 12, 13, 0x1c, 0x1d, 0x1e, 0x1f, 0x20, 0x1680, 0x2000, 0x2001, 0x2002, 0x2003, 0x2004, 0x2005, 0x2006,
  0x2008, 0x2009, 0x200a, 0x2028, 0x2029, 0x205f, 0x3000,
]);

/** `String.isBlank()` de Java. */
export function estBlanc(source: string): boolean {
  for (let rang = 0; rang < source.length; rang++) {
    if (!BLANCS_JAVA.has(source.charCodeAt(rang))) {
      return false;
    }
  }
  return true;
}

/** `String.trim()` de Java : retire aux bords tout caractère de code inférieur ou égal à l'espace. */
export function rogner(source: string): string {
  let debut = 0;
  let fin = source.length;
  while (debut < fin && source.charCodeAt(debut) <= 32) debut++;
  while (fin > debut && source.charCodeAt(fin - 1) <= 32) fin--;
  return source.substring(debut, fin);
}

/** `String.equalsIgnoreCase` de Java : même longueur, et chaque caractère égal en majuscule ou en minuscule. */
export function egalesSansCasse(a: string, b: string): boolean {
  if (a.length !== b.length) {
    return false;
  }
  for (let rang = 0; rang < a.length; rang++) {
    const x = a.charAt(rang);
    const y = b.charAt(rang);
    if (x !== y && x.toUpperCase() !== y.toUpperCase() && x.toLowerCase() !== y.toLowerCase()) {
      return false;
    }
  }
  return true;
}

/* --------------------------------------------------------------- Jours civils (calendrier de java.time) */

function estBissextile(annee: number): boolean {
  return annee % 4 === 0 && (annee % 100 !== 0 || annee % 400 === 0);
}

/** Jours depuis le 1970-01-01 au calendrier grégorien proleptique, comme `LocalDate.toEpochDay`. */
export function joursDepuisEpoque(annee: number, mois: number, jour: number): number {
  const a = mois <= 2 ? annee - 1 : annee;
  const ere = Math.floor(a / 400);
  const anneeDeLEre = a - ere * 400;
  const jourDeLAnnee = Math.floor((153 * (mois + (mois > 2 ? -3 : 9)) + 2) / 5) + jour - 1;
  const jourDeLEre = anneeDeLEre * 365 + Math.floor(anneeDeLEre / 4) - Math.floor(anneeDeLEre / 100) + jourDeLAnnee;
  return ere * 146097 + jourDeLEre - 719468;
}

/** Année, mois et jour d'un nombre de jours depuis le 1970-01-01, comme `LocalDate.ofEpochDay`. */
export function civil(jours: number): readonly [number, number, number] {
  const z = jours + 719468;
  const ere = Math.floor(z / 146097);
  const jourDeLEre = z - ere * 146097;
  const anneeDeLEre = Math.floor((jourDeLEre - Math.floor(jourDeLEre / 1460) + Math.floor(jourDeLEre / 36524)
    - Math.floor(jourDeLEre / 146096)) / 365);
  const jourDeLAnnee = jourDeLEre - (365 * anneeDeLEre + Math.floor(anneeDeLEre / 4) - Math.floor(anneeDeLEre / 100));
  const moisDecale = Math.floor((5 * jourDeLAnnee + 2) / 153);
  const jour = jourDeLAnnee - Math.floor((153 * moisDecale + 2) / 5) + 1;
  const mois = moisDecale + (moisDecale < 10 ? 3 : -9);
  return [anneeDeLEre + ere * 400 + (mois <= 2 ? 1 : 0), mois, jour];
}

const deux = (n: number): string => String(n).padStart(2, '0');

export function ecrireJour(jours: number): string {
  const [annee, mois, jour] = civil(jours);
  return `${String(annee).padStart(4, '0')}-${deux(mois)}-${deux(jour)}`;
}

const DATE = /^([0-9]{4})-([0-9]{2})-([0-9]{2})$/;

/** Un jour civil « AAAA-MM-JJ » qui existe; tout le reste est inconnu (`Fonctions.jour`). */
export function lireJour(saisi: string): Valeur {
  const parties = DATE.exec(saisi);
  if (!parties) {
    return NUL;
  }
  const [annee, mois, jour] = [Number(parties[1]), Number(parties[2]), Number(parties[3])];
  const longueurs = [31, estBissextile(annee) ? 29 : 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31];
  if (mois < 1 || mois > 12 || jour < 1 || jour > (longueurs[mois - 1] as number)) {
    return NUL;
  }
  return { nature: 'jour', valeur: joursDepuisEpoque(annee, mois, jour) };
}

const NOMBRE_SAISI = /^-?[0-9]+([.,][0-9]+)?$/;

/** Un nombre saisi : chiffres, signe moins, virgule ou point décimal (`Fonctions.nombreSaisi`). */
export function lireNombre(saisi: string): Valeur {
  return NOMBRE_SAISI.test(saisi) ? nombre(Number(saisi.replace(',', '.'))) : NUL;
}

/* --------------------------------------------------------------- Écriture */

/** Nombre arrondi au millionième, sans zéro superflu ni notation scientifique (`Formatage.nombre`). */
export function ecrireNombre(valeur: number): string {
  const arrondi = Math.abs(valeur) < SANS_ARRONDI_D_ECRITURE
    ? Math.round(valeur * MILLIONIEME) / MILLIONIEME : valeur;
  return String(arrondi === 0 ? 0 : arrondi);
}

/** Représentation canonique, identique à `Valeur.decrire()` du serveur — celle des vecteurs de conformité. */
export function decrire(valeur: Valeur): string {
  switch (valeur.nature) {
    case 'nombre':
      return `nombre:${ecrireNombre(valeur.valeur)}`;
    case 'texte':
      return `texte:${valeur.valeur}`;
    case 'booleen':
      return valeur.valeur ? 'booleen:vrai' : 'booleen:faux';
    case 'jour':
      return `jour:${ecrireJour(valeur.valeur)}`;
    case 'liste':
      return `liste:[${valeur.elements.map(decrire).join(',')}]`;
    default:
      return 'nul';
  }
}

/** Valeur écrite dans la fiche : « OUI »/« NON » pour un booléen, rien pour l'inconnu (`Formatage.pourLaFiche`). */
export function pourLaFiche(valeur: Valeur): string {
  switch (valeur.nature) {
    case 'nombre':
      return ecrireNombre(valeur.valeur);
    case 'texte':
      return valeur.valeur;
    case 'booleen':
      return valeur.valeur ? 'OUI' : 'NON';
    case 'jour':
      return ecrireJour(valeur.valeur);
    case 'liste':
      return valeur.elements.map(pourLaFiche).filter((element) => element.length > 0).join(',');
    default:
      return '';
  }
}
