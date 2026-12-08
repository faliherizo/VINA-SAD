import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, from, switchMap, throwError } from 'rxjs';

import { ContexteUtilisateur } from './contexte-utilisateur';
import { Traduction, libellesDeLEcran, LibellesDeLInterface } from './libelles';
import { LIBELLES_DES_REFUS } from './libelles-des-refus';
import { Notifications } from './notifications';
import { Reauthentification } from './reauthentification';
import { RefusDuServeur } from './refus-du-serveur';
import { SANS_ANNONCE } from './sans-annonce';
import { Session } from './session';

export { SANS_ANNONCE } from './sans-annonce';

/** En-tête par lequel le serveur dit pourquoi il refuse une session (ADR-0025). */
export const ENTETE_SESSION = 'X-Telesoin-Session';

/**
 * Transmet l'identité et l'établissement de l'utilisateur au serveur.
 *
 * <strong>Provisoire</strong>, en miroir du `FournisseurContexte` côté serveur : la cible est
 * l'authentification OpenID Connect selon le patron « backend for frontend » à témoin HttpOnly, où
 * le navigateur ne porte plus aucune habilitation. Ces en-têtes disparaîtront à ce moment-là.
 */
export const intercepteurContexte: HttpInterceptorFn = (demande, suivant) => {
  const contexte = inject(ContexteUtilisateur);
  const utilisateur = contexte.utilisateur();
  /*
   * La langue choisie accompagne chaque requête (ADR-0121) : les valeurs que le serveur rend (référentiels)
   * et les refus qu'il rédige lui-même suivent la langue de l'interface. Une requête qui fixe sa propre
   * langue la garde.
   */
  const requete = demande.headers.has('Accept-Language')
    ? demande
    : demande.clone({ setHeaders: { 'Accept-Language': inject(LibellesDeLInterface).langueChoisie() } });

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
 * Le serveur répond en `application/problem+json` : le champ `detail` est déjà rédigé à l'intention de
 * l'intervenant, et sa propriété `langue` dit en quelle langue (ADR-0121). Aucune trace technique n'est
 * présentée.
 */
export const intercepteurErreurs: HttpInterceptorFn = (requete, suivant) => {
  const notifications = inject(Notifications);
  const refus = inject(RefusDuServeur);
  const langue = inject(LibellesDeLInterface).langueServie;
  const t = libellesDeLEcran(LIBELLES_DES_REFUS, { annonce: false });

  return suivant(requete).pipe(
    catchError((erreur: HttpErrorResponse) => {
      refus.recevoir(erreur.error?.detail, erreur.error?.langue);
      // La sonde de session est muette : au démarrage, l'absence de session est le cas normal
      // d'un visiteur non connecté, et l'annoncer comme une erreur ferait s'ouvrir un bandeau
      // rouge sur l'écran de connexion lui-même.
      // Un refus d'encadrement de session (inactivité, revalidation, réauthentification, second
      // facteur à enrôler) n'est pas une erreur à annoncer : il est traité par
      // l'intercepteur de session, qui conduit à l'écran qui convient.
      // Une session perdue (401 hors des adresses de session) n'est pas une erreur de l'écran : chaque requête en
      // vol la constaterait, et l'on voyait une pile de « Une erreur est survenue » à l'ouverture comme à chaque
      // changement de page. L'intercepteur de session la traite, une fois, en conduisant à la connexion.
      if (
        !requete.context.get(SANS_ANNONCE) &&
        !estUneSondeDeSession(requete.url, requete.method) &&
        !erreur.headers?.get(ENTETE_SESSION) &&
        !estUneSessionPerdue(erreur, requete.url)
      ) {
        notifications.erreur(titrePour(erreur, t), erreur.error?.detail ?? undefined, langue());
      }
      return throwError(() => erreur);
    }),
  );
};

/**
 * Vrai pour un refus d'authentification d'une requête ordinaire : la session a pris fin côté serveur (expirée,
 * fermée ailleurs). Les adresses de session elles-mêmes sont exclues : un mot de passe ou un code refusé à la
 * connexion ou à la réauthentification est une erreur à dire, à l'écran qui l'a demandée.
 */
function estUneSessionPerdue(erreur: unknown, url: string): boolean {
  return erreur instanceof HttpErrorResponse && erreur.status === 401 && !/\/api\/session(\/|\?|$)/.test(url);
}

function estUneSondeDeSession(url: string, methode: string): boolean {
  return url.endsWith('/api/session') && (methode === 'GET' || methode === 'DELETE');
}

/** Code stable d'une fonction appartenant à un module que l'établissement n'a pas (US-104). */
const MODULE_INDISPONIBLE = 'erreur.module-indisponible';

function titrePour(erreur: HttpErrorResponse, t: Traduction<keyof typeof LIBELLES_DES_REFUS>): string {
  // « Introuvable » laisserait croire à une panne ou à un lien mort : la fonction existe, mais
  // l'établissement ne l'a pas — c'est à son administration, non au soutien technique, qu'il faut
  // s'adresser.
  if (erreur.error?.code === MODULE_INDISPONIBLE) {
    return t('erreur.module-indisponible.titre');
  }
  switch (erreur.status) {
    case 0:
      return t('erreur.injoignable');
    case 403:
      return t('erreur.acces-refuse');
    case 404:
      return t('erreur.introuvable');
    case 422:
      return t('erreur.refusee');
    default:
      return t('erreur.autre');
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
 *       doit être revisité;</li>
 *   <li><strong>révocation</strong> — compte retiré ou établissement suspendu : retour à la connexion.</li>
 * </ul>
 *
 * <p>Un refus sans code, hors des adresses de session, dit que la session n'existe plus côté serveur : expirée ou
 * fermée ailleurs, alors que l'onglet garde l'identité. La fin de session est alors constatée une fois — identité
 * effacée, retour à la connexion avec son motif — comme le fait la sonde au démarrage.
 */
export const intercepteurSession: HttpInterceptorFn = (requete, suivant) => {
  const reauthentification = inject(Reauthentification);
  const routeur = inject(Router);
  const session = inject(Session);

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
      } else if (code === 'revocation') {
        // Compte retiré ou établissement suspendu (ADR-0118) : la session est fermée, la connexion seule reste.
        void routeur.navigate(['/connexion']);
      } else if (code === 'revalidation' && erreur instanceof HttpErrorResponse) {
        const etablissement = erreur.headers.get('X-Telesoin-Etablissement-Federation') ?? '';
        void routeur.navigate(['/connexion'], { queryParams: { revalidation: etablissement } });
      } else if (!code && estUneSessionPerdue(erreur, requete.url)) {
        session.constaterLaFinDeSession(erreur);
      }
      return throwError(() => erreur);
    }),
  );
};
