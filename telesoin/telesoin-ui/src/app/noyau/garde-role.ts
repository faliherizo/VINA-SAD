import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { ContexteUtilisateur, Role } from './contexte-utilisateur';
import { Notifications } from './notifications';

/**
 * Refuse l'accès à un écran dont le serveur refuserait toutes les actions.
 *
 * <p>Certains écrans n'ont pas de mode « lecture seule » : l'éditeur de protocoles et celui de
 * questionnaires n'existent que pour écrire. Les ouvrir à qui ne peut pas écrire donne une page qui
 * paraît fonctionner jusqu'au premier enregistrement, refusé par le serveur — et l'utilisateur en
 * conclut que l'application est cassée, non qu'il n'a pas ce droit.
 *
 * <p>Comme {@code gardeAuthentification}, cette garde <strong>ne protège rien</strong> : elle se
 * contourne depuis la console, et c'est le cas d'utilisation qui décide réellement. Elle évite
 * seulement de conduire quelqu'un dans une impasse — et le lui dit, au lieu de le laisser deviner.
 */
export function gardeRoles(...rolesAdmis: readonly Role[]): CanActivateFn {
  return () => {
    const contexte = inject(ContexteUtilisateur);
    const routeur = inject(Router);
    const notifications = inject(Notifications);

    if (contexte.possedeUnDes(...rolesAdmis)) {
      return true;
    }

    notifications.erreur(
      'Écran non accessible',
      "Votre habilitation ne permet pas d'ouvrir cet écran. Adressez-vous à la personne qui " +
        'gère les accès de votre établissement.',
    );
    return routeur.createUrlTree(['/accueil']);
  };
}
