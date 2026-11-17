import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';

import { ContexteUtilisateur } from './contexte-utilisateur';
import { Notifications } from './notifications';

/**
 * Transmet l'identité et l'établissement de l'utilisateur au serveur.
 *
 * <strong>Provisoire</strong>, en miroir du `FournisseurContexte` côté serveur : la cible est
 * l'authentification OpenID Connect selon le patron « backend for frontend » à témoin HttpOnly, où
 * le navigateur ne porte plus aucune habilitation. Ces en-têtes disparaîtront à ce moment-là.
 */
export const intercepteurContexte: HttpInterceptorFn = (requete, suivant) => {
  const contexte = inject(ContexteUtilisateur);
  const utilisateur = contexte.utilisateur();

  if (!utilisateur) {
    return suivant(requete);
  }

  return suivant(
    requete.clone({
      setHeaders: {
        'X-Telesoin-Utilisateur': utilisateur.identifiant,
        'X-Telesoin-Etablissement': utilisateur.etablissement,
        'X-Telesoin-Roles': utilisateur.roles.join(','),
      },
    }),
  );
};

/**
 * Traduit les erreurs du serveur en messages destinés à l'utilisateur.
 *
 * Le serveur répond en `application/problem+json` : le champ `detail` est déjà rédigé en français à
 * l'intention de l'intervenant. Aucune trace technique n'est présentée.
 */
export const intercepteurErreurs: HttpInterceptorFn = (requete, suivant) => {
  const notifications = inject(Notifications);

  return suivant(requete).pipe(
    catchError((erreur: HttpErrorResponse) => {
      // La sonde de session est muette : au démarrage, l'absence de session est le cas normal
      // d'un visiteur non connecté, et l'annoncer comme une erreur ferait s'ouvrir un bandeau
      // rouge sur l'écran de connexion lui-même.
      if (!estUneSondeDeSession(requete.url, requete.method)) {
        notifications.erreur(titrePour(erreur), erreur.error?.detail ?? undefined);
      }
      return throwError(() => erreur);
    }),
  );
};

function estUneSondeDeSession(url: string, methode: string): boolean {
  return url.endsWith('/api/session') && (methode === 'GET' || methode === 'DELETE');
}

/** Code stable d'une fonction appartenant à un module que l'établissement n'a pas (US-104). */
const MODULE_INDISPONIBLE = 'erreur.module-indisponible';

function titrePour(erreur: HttpErrorResponse): string {
  // « Introuvable » laisserait croire à une panne ou à un lien mort : la fonction existe, mais
  // l'établissement ne l'a pas — c'est à son administration, non au soutien technique, qu'il faut
  // s'adresser.
  if (erreur.error?.code === MODULE_INDISPONIBLE) {
    return 'Fonction non offerte à votre établissement';
  }
  switch (erreur.status) {
    case 0:
      return 'Service injoignable';
    case 403:
      return 'Accès refusé';
    case 404:
      return 'Ressource introuvable';
    case 422:
      return 'Opération refusée';
    default:
      return 'Une erreur est survenue';
  }
}
