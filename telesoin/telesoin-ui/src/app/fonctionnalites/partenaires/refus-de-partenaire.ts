import { HttpErrorResponse } from '@angular/common/http';

import { Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_REFUS_DE_PARTENAIRE } from './libelles-refus-de-partenaire';

/** Le refus du serveur en clair : son « detail », déjà rédigé en français, ou un message de repli traduit. */
export function refusDePartenaire(
  erreur: unknown,
  traduire: Traduction<keyof typeof LIBELLES_REFUS_DE_PARTENAIRE> = livre(LIBELLES_REFUS_DE_PARTENAIRE),
): string {
  if (erreur instanceof HttpErrorResponse) {
    const detail: unknown = erreur.error?.detail;
    if (typeof detail === 'string' && detail.trim()) return detail;
    if (erreur.status === 403) return traduire('ecran.refus-de-partenaire.permission');
    if (erreur.status === 404) return traduire('ecran.refus-de-partenaire.introuvable');
  }
  return traduire('ecran.refus-de-partenaire.refus');
}
