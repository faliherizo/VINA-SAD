import { DatePipe, DecimalPipe, registerLocaleData } from '@angular/common';
import localeEnCa from '@angular/common/locales/en-CA';
import localeFrCa from '@angular/common/locales/fr-CA';
import { Pipe, PipeTransform, inject } from '@angular/core';

import { CodeDeLangue } from './langues';
import { LibellesDeLInterface } from './libelles';

/**
 * Dates et nombres au format de la langue servie (critère 1.2, ADR-0121).
 *
 * <p>Le français canadien est la langue de la plateforme (Contrat 10.03); l'anglais canadien suit le choix de la
 * personne. La région reste le Canada : une date se lit « 25 nov. 2026 » ou « Nov 25, 2026 », jamais selon une
 * convention étrangère au réseau.
 */
// Enregistrées ici, avec les tubes qui s'en servent : un écran qui les importe n'échoue jamais faute de données.
registerLocaleData(localeFrCa);
registerLocaleData(localeEnCa);

const REGIONS: Readonly<Record<CodeDeLangue, string>> = { fr: 'fr-CA', en: 'en-CA' };

/** L'étiquette régionale d'une langue de l'interface (`fr-CA`, `en-CA`). */
export function regionDe(langue: CodeDeLangue): string {
  return REGIONS[langue];
}

/**
 * La région de la langue que la page annonce (`<html lang>`, tenu par {@link LibellesDeLInterface}) : pour les
 * dates et montants composés dans le code, hors d'un gabarit. Le français canadien à défaut.
 */
export function regionDuDocument(): string {
  return document.documentElement.lang === 'en' ? REGIONS.en : REGIONS.fr;
}

/**
 * Le tube `date` d'Angular, à la langue servie plutôt qu'à la langue fixée au démarrage.
 *
 * <p>Impur, à dessein : il relit la langue servie — un signal — à chaque rendu, si bien qu'un changement de langue
 * remet à jour chaque date affichée sans recharger la page. Mêmes arguments que le tube d'Angular; une région
 * explicite l'emporte.
 */
@Pipe({ name: 'date', pure: false })
export class DateRegionale implements PipeTransform {
  private readonly libelles = inject(LibellesDeLInterface);
  private readonly angulaire = new DatePipe(REGIONS.fr);

  transform(valeur: Date | string | number | null | undefined, format?: string, fuseau?: string, region?: string): string | null {
    return this.angulaire.transform(valeur, format, fuseau, region ?? regionDe(this.libelles.langueServie()));
  }
}

/** Le tube `number` d'Angular, à la langue servie (voir {@link DateRegionale}). */
@Pipe({ name: 'number', pure: false })
export class NombreRegional implements PipeTransform {
  private readonly libelles = inject(LibellesDeLInterface);
  private readonly angulaire = new DecimalPipe(REGIONS.fr);

  transform(valeur: number | string | null | undefined, chiffres?: string, region?: string): string | null {
    return this.angulaire.transform(valeur, chiffres, region ?? regionDe(this.libelles.langueServie()));
  }
}
