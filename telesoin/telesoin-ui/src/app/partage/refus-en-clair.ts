import { HttpErrorResponse } from '@angular/common/http';

/**
 * Le refus du serveur en clair, pour l'afficher dans le flux de l'écran, à côté du geste refusé : le
 * « detail » d'un problem+json, déjà rédigé en français par le serveur, ou un message de repli qui dit quoi
 * faire.
 */
export function refusEnClair(erreur: unknown): string {
  if (erreur instanceof HttpErrorResponse) {
    const detail: unknown = erreur.error?.detail;
    if (typeof detail === 'string' && detail.trim()) {
      return detail;
    }
    if (erreur.status === 403) {
      return 'Vous n’avez pas la permission de faire ce geste.';
    }
  }
  return 'Le serveur a refusé la demande : vérifiez la saisie, puis réessayez.';
}
