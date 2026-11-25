import { HttpErrorResponse } from '@angular/common/http';
import { Traduction, livre } from '../noyau/libelles';
import { LIBELLES_REFUS_EN_CLAIR } from './libelles-refus-en-clair';

/**
 * Le refus du serveur en clair, pour l'afficher dans le flux de l'écran, à côté du geste refusé : le
 * « detail » d'un problem+json, déjà rédigé en français par le serveur, ou un message de repli qui dit quoi
 * faire.
 */
export function refusEnClair(erreur: unknown, traduire: Traduction<keyof typeof LIBELLES_REFUS_EN_CLAIR> = livre(LIBELLES_REFUS_EN_CLAIR)): string {
  if (erreur instanceof HttpErrorResponse) {
    const detail: unknown = erreur.error?.detail;
    if (typeof detail === 'string' && detail.trim()) {
      return detail;
    }
    if (erreur.status === 403) {
      return traduire('ecran.refus-en-clair.vous-n-avez-pas-la-permission-de-faire');
    }
  }
  return traduire('ecran.refus-en-clair.le-serveur-a-refuse-la-demande-verifiez');
}
