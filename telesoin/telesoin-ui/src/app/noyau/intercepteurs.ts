import { HttpContextToken, HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, from, switchMap, throwError } from 'rxjs';

import { ContexteUtilisateur } from './contexte-utilisateur';
import { Notifications } from './notifications';
import { Reauthentification } from './reauthentification';

/** En-tête par lequel le serveur dit pourquoi il refuse une session (ADR-0025). */
export const ENTETE_SESSION = 'X-Telesoin-Session';

/**
 * Requête dont l'échec ne s'annonce pas : l'appelant a de quoi s'en passer.
 *
 * <p>C'est le cas des libellés de l'interface (critère 1.2, ADR-0087) : s'ils ne peuvent pas être lus,
 * l'interface garde ses libellés livrés. Annoncer cet échec ouvrirait un message d'erreur à chaque
 * chargement, pour une panne que personne n'a à corriger.
 */
export const SANS_ANNONCE = new HttpContextToken<boolean>(() => false);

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
      // Un refus d'encadrement de session (inactivité, revalidation, réauthentification, second
      // facteur à enrôler) n'est pas une erreur à annoncer : il est traité par
      // l'intercepteur de session, qui conduit à l'écran qui convient.
      if (
        !requete.context.get(SANS_ANNONCE) &&
        !estUneSondeDeSession(requete.url, requete.method) &&
        !erreur.headers?.get(ENTETE_SESSION)
      ) {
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

/**
 * Encadrement de la session (devis 18.5, 18.7, 18.9, 18.14; ADR-0025).
 *
 * <p>Le serveur dit, par un code stable, pourquoi il refuse une requête d'une session ouverte :
 *
 * <ul>
 *   <li><strong>réauthentification exigée</strong> — la boîte de confirmation s'ouvre, et l'action
 *       est rejouée une fois l'identité confirmée : la personne n'a pas à la refaire;</li>
 *   <li><strong>second facteur à enrôler</strong> — conduite à son inscription, seule chose que la
 *       session permet;</li>
 *   <li><strong>inactivité</strong> ou <strong>revalidation institutionnelle</strong> — retour à la
 *       connexion, avec le motif, et, pour la revalidation, l'établissement dont le fournisseur
 *       doit être revisité.</li>
 * </ul>
 */
export const intercepteurSession: HttpInterceptorFn = (requete, suivant) => {
  const reauthentification = inject(Reauthentification);
  const routeur = inject(Router);

  return suivant(requete).pipe(
    catchError((erreur: unknown) => {
      const code = erreur instanceof HttpErrorResponse ? erreur.headers?.get(ENTETE_SESSION) : null;
      if (code === 'reauthentification-exigee') {
        return from(reauthentification.demander()).pipe(
          switchMap((aboutie) => (aboutie ? suivant(requete) : throwError(() => erreur))),
        );
      }
      if (code === 'second-facteur-a-enroler') {
        void routeur.navigate(['/second-facteur-requis']);
      } else if (code === 'inactivite') {
        void routeur.navigate(['/connexion'], { queryParams: { motif: 'inactivite' } });
      } else if (code === 'revalidation' && erreur instanceof HttpErrorResponse) {
        const etablissement = erreur.headers.get('X-Telesoin-Etablissement-Federation') ?? '';
        void routeur.navigate(['/connexion'], { queryParams: { revalidation: etablissement } });
      }
      return throwError(() => erreur);
    }),
  );
};
