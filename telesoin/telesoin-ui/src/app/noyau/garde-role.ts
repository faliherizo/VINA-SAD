import { inject } from '@angular/core';
import { CanActivateFn, Router, UrlTree } from '@angular/router';

import { ContexteUtilisateur, Role } from './contexte-utilisateur';
import { LibellesDeLInterface, libellesDeLEcran } from './libelles';
import { LIBELLES_DES_REFUS } from './libelles-des-refus';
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
  return () => (inject(ContexteUtilisateur).possedeUnDes(...rolesAdmis) ? true : refuser());
}

/**
 * Comme {@link gardeRoles}, mais décidée par permission (DYN-09, FONC-T01), pour les adresses hors du
 * plan de navigation — le dossier d'un usager.
 *
 * <p>Même décision que le cas d'utilisation : la permission dès que la session la rend, les rôles de
 * départ sinon. Une liste de rôles ici aurait refusé à un rôle personnalisé le dossier que sa
 * permission lui ouvre. La portée d'équipe, elle, ne se juge qu'au serveur, usager par usager : un
 * dossier hors de ses équipes s'ouvre donc, puis dit le refus et sa raison.
 *
 * @param rolesDeDepart rôles codés dont le modèle contient la permission, recopiés de l'appel
 *                      {@code exigerPermission} du cas d'utilisation.
 */
export function gardePermission(permission: string, ...rolesDeDepart: readonly Role[]): CanActivateFn {
  return () =>
    inject(ContexteUtilisateur).possedeLaPermission(permission, ...rolesDeDepart) ? true : refuser();
}

/** Renvoie à l'accueil en disant pourquoi, plutôt que d'ouvrir un écran dont tout serait refusé. */
function refuser(): UrlTree {
  const t = libellesDeLEcran(LIBELLES_DES_REFUS, { annonce: false });
  // La langue du message est celle des libellés qui l'ont composé : ils peuvent changer une fois chargés.
  const langue = inject(LibellesDeLInterface).langueServie();
  inject(Notifications).erreur(
    t('garde.non-accessible'),
    t('garde.non-accessible.precision'),
      langue,
  );
  return inject(Router).createUrlTree(['/accueil']);
}
