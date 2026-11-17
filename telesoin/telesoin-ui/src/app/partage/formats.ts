import { Pipe, PipeTransform } from '@angular/core';

/**
 * Formats d'affichage repris du socle `angular-tra` (`TelephoneUtils`, `CodePostalPipe`),
 * regroupés ici et réécrits sans mutation.
 */

/** `5145551234#204` devient `514 555-1234 poste 204`. */
export function formaterTelephone(brut: string | null | undefined, avecPoste = true): string {
  if (!brut) {
    return '';
  }
  const [numero, poste] = brut.split('#');
  const chiffres = numero.replace(/\D/g, '');

  if (chiffres.length < 10) {
    return brut;
  }
  const formate = `${chiffres.slice(0, 3)} ${chiffres.slice(3, 6)}-${chiffres.slice(6, 10)}`;
  return avecPoste && poste ? `${formate} poste ${poste}` : formate;
}

/** `h2x1y4` devient `H2X 1Y4`. */
export function formaterCodePostal(brut: string | null | undefined): string {
  if (!brut) {
    return '';
  }
  const compact = brut.toUpperCase().replace(/\s/g, '');
  return compact.length === 6 ? `${compact.slice(0, 3)} ${compact.slice(3)}` : compact;
}

@Pipe({ name: 'telephone' })
export class TelephonePipe implements PipeTransform {
  transform(valeur: string | null | undefined, avecPoste = true): string {
    return formaterTelephone(valeur, avecPoste);
  }
}

@Pipe({ name: 'codePostal' })
export class CodePostalPipe implements PipeTransform {
  transform(valeur: string | null | undefined): string {
    return formaterCodePostal(valeur);
  }
}

/**
 * Ancienneté en clair : « il y a 12 min », « il y a 3 h », « il y a 2 j ».
 *
 * L'unité change avec l'ordre de grandeur : sur une file d'alertes, savoir qu'une alerte a
 * quarante minutes importe ; savoir qu'elle en a 2 843 n'aide personne.
 */
@Pipe({ name: 'anciennete' })
export class AnciennetePipe implements PipeTransform {
  transform(minutes: number | null | undefined): string {
    if (minutes === null || minutes === undefined) {
      return '';
    }

    /*
     * L'unité est choisie sur la valeur *arrondie*, non sur la valeur brute.
     *
     * L'inverse produisait deux affichages absurdes, et il a fallu un essai de borne pour les
     * voir : cinquante-neuf minutes et demie passaient le test « moins de soixante », puis
     * s'arrondissaient à soixante — « il y a 60 min ». De même, vingt-trois heures et cinquante
     * minutes donnaient « il y a 24 h ». Aucun des deux n'est faux au sens strict ; les deux
     * trahissent une machine là où la personne attend une durée.
     */
    const enMinutes = Math.round(minutes);
    if (enMinutes < 1) {
      return "à l'instant";
    }
    if (enMinutes < 60) {
      return `il y a ${enMinutes} min`;
    }

    const enHeures = Math.round(minutes / 60);
    if (enHeures < 24) {
      return `il y a ${enHeures} h`;
    }
    return `il y a ${Math.round(minutes / (60 * 24))} j`;
  }
}
