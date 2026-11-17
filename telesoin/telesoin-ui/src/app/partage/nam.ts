import { Directive, HostListener, Pipe, PipeTransform, inject } from '@angular/core';
import { AbstractControl, NgControl, ValidationErrors, ValidatorFn } from '@angular/forms';

/**
 * Numéro d'assurance maladie du Québec (NAM).
 *
 * L'algorithme de contrôle est repris du socle `angular-tra`
 * (`sigct-ui-ng-lib/src/lib/utils/nam-validator.ts`), réécrit ici en TypeScript strict, sans
 * variables mutables ni tableau de correspondance à parcours linéaire. Le comportement reste
 * identique — y compris la levée d'ambiguïté de siècle par un second essai sur l'année moins cent
 * ans — et il est vérifié par les mêmes cas que la version Java du serveur.
 */

const LONGUEUR = 12;
const STRUCTURE = /^[A-Z]{4}\d{8}$/;

/** Table de conversion caractère -> code, reprise telle quelle du socle existant. */
const CODES: ReadonlyMap<string, number> = new Map([
  ...'ABCDEFGHI'.split('').map((lettre, index): [string, number] => [lettre, 193 + index]),
  ...'JKLMNOPQR'.split('').map((lettre, index): [string, number] => [lettre, 209 + index]),
  ...'STUVWXYZ'.split('').map((lettre, index): [string, number] => [lettre, 226 + index]),
  ...'0123456789'.split('').map((chiffre, index): [string, number] => [chiffre, 240 + index]),
]);

/** Retire les séparateurs et met en majuscules : `abcd-1234-5678` devient `ABCD12345678`. */
export function normaliserNam(brut: string | null | undefined): string {
  return (brut ?? '').toUpperCase().replace(/[^A-Z0-9]/g, '');
}

/** Présentation lisible en trois groupes de quatre. */
export function formaterNam(brut: string | null | undefined): string {
  const normalise = normaliserNam(brut);
  if (normalise.length <= 4) {
    return normalise;
  }
  if (normalise.length <= 8) {
    return `${normalise.slice(0, 4)}-${normalise.slice(4)}`;
  }
  return `${normalise.slice(0, 4)}-${normalise.slice(4, 8)}-${normalise.slice(8)}`;
}

export function namEstValide(brut: string | null | undefined): boolean {
  const nam = normaliserNam(brut);
  return nam.length === LONGUEUR && STRUCTURE.test(nam) && chiffreDeControleEstValide(nam);
}

/** Le sexe est encodé dans le mois : majoré de cinquante pour le féminin. */
export function namEstFeminin(brut: string): boolean {
  const nam = normaliserNam(brut);
  return Number(nam.slice(6, 8)) > 50;
}

function chiffreDeControleEstValide(nam: string): boolean {
  const anneeCourte = Number(nam.slice(4, 6));
  const moisEncode = Number(nam.slice(6, 8));
  const feminin = moisEncode > 50;
  const mois = feminin ? moisEncode - 50 : moisEncode;
  const jour = Number(nam.slice(8, 10));

  if (mois < 1 || mois > 12 || jour < 1 || jour > 31) {
    return false;
  }

  const controle = Number(nam.charAt(11));
  const parametres = { nom: nam.slice(0, 4), sexe: feminin ? 'F' : 'M', mois, jour, jumeau: nam.charAt(10) };

  return (
    controle === dernierChiffre(somme({ ...parametres, annee: 1900 + anneeCourte })) ||
    controle === dernierChiffre(somme({ ...parametres, annee: 1800 + anneeCourte }))
  );
}

interface Composantes {
  readonly nom: string;
  readonly annee: number;
  readonly sexe: string;
  readonly mois: number;
  readonly jour: number;
  readonly jumeau: string;
}

function somme({ nom, annee, sexe, mois, jour, jumeau }: Composantes): number {
  const anneeTexte = String(annee);
  const moisTexte = String(mois).padStart(2, '0');
  const jourTexte = String(jour).padStart(2, '0');

  const ponderations: readonly [string, number][] = [
    [nom.charAt(0), 1], [nom.charAt(1), 3], [nom.charAt(2), 7], [nom.charAt(3), 9],
    [anneeTexte.charAt(0), 1], [anneeTexte.charAt(1), 7], [anneeTexte.charAt(2), 1], [anneeTexte.charAt(3), 3],
    [sexe, 4],
    [moisTexte.charAt(0), 5], [moisTexte.charAt(1), 7],
    [jourTexte.charAt(0), 6], [jourTexte.charAt(1), 9],
    [jumeau, 1],
  ];

  return ponderations.reduce((total, [caractere, poids]) => total + (CODES.get(caractere) ?? 0) * poids, 0);
}

function dernierChiffre(valeur: number): number {
  return Math.abs(valeur) % 10;
}

/** Validateur de formulaire. Un champ vide est laissé à `Validators.required`. */
export function validateurNam(): ValidatorFn {
  return (controle: AbstractControl): ValidationErrors | null => {
    const valeur = controle.value as string | null;
    if (!valeur) {
      return null;
    }
    return namEstValide(valeur) ? null : { nam: true };
  };
}

@Pipe({ name: 'nam' })
export class NamPipe implements PipeTransform {
  transform(valeur: string | null | undefined): string {
    return formaterNam(valeur);
  }
}

/**
 * Masque de saisie : majuscules, caractères non alphanumériques écartés, structure
 * « quatre lettres puis huit chiffres » imposée à la frappe comme au collage.
 */
@Directive({ selector: '[tsMasqueNam]' })
export class MasqueNam {
  private readonly controle = inject(NgControl, { optional: true });

  @HostListener('input', ['$event'])
  aLaSaisie(evenement: Event): void {
    const champ = evenement.target as HTMLInputElement;
    const nettoye = this.nettoyer(champ.value);

    if (champ.value !== nettoye) {
      champ.value = nettoye;
    }
    this.controle?.control?.setValue(nettoye, { emitEvent: false });
  }

  private nettoyer(valeur: string): string {
    const normalise = normaliserNam(valeur).slice(0, LONGUEUR);
    const lettres = normalise.slice(0, 4).replace(/[^A-Z]/g, '');
    const chiffres = normalise.slice(lettres.length).replace(/\D/g, '');
    return lettres + chiffres;
  }
}
