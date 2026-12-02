import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { ContexteUtilisateur } from './contexte-utilisateur';
import { EcransOuverts, entreeDuPlan, porteDeLEcran, rolesDuChemin } from './ecrans-ouverts';
import { LibellesDeLInterface, libellesDeLEcran } from './libelles';
import { LIBELLES_DES_REFUS } from './libelles-des-refus';
import { Notifications } from './notifications';

/**
 * Refuse d'ouvrir un écran que le serveur ne déclare pas ouvert à la personne (US-105, FONC-T06,
 * DYN-09 incrément 2).
 *
 * <p>Le menu ne le propose déjà plus; reste l'adresse tapée, le signet, le lien reçu par courriel.
 * Comme les autres gardes, elle ne protège rien — l'API refuse d'elle-même —, mais elle dit
 * pourquoi, au lieu d'ouvrir un écran dont chaque bouton échouerait.
 *
 * <p>Elle remplace, pour les écrans du plan, la liste de rôles que chaque route recopiait : la
 * réponse du serveur tient compte des permissions, et ouvre donc l'écran à un rôle personnalisé.
 * Tant que cette réponse n'est pas connue (panne passagère), les rôles du plan décident.
 */
export const gardeEcranOuvert: CanActivateFn = async (_route, etat) => {
  const ecrans = inject(EcransOuverts);
  const contexte = inject(ContexteUtilisateur);
  const routeur = inject(Router);
  const notifications = inject(Notifications);
  const t = libellesDeLEcran(LIBELLES_DES_REFUS, { annonce: false });
  const servie = inject(LibellesDeLInterface).langueServie;

  const entree = entreeDuPlan(etat.url);
  if (entree === null) {
    return true;
  }
  await ecrans.charger();
  const porte = porteDeLEcran(entree);
  if (porte !== null && ecrans.ouvertParLeServeur(porte) === true) {
    return true;
  }
  const servi = ecrans.ouvertParLeServeur(entree);
  const parSesRoles = contexte.possedeUnDes(...rolesDuChemin(entree));
  if (servi === true || (servi === null && parSesRoles)) {
    return true;
  }
  if (servi === false && parSesRoles) {
    // Ses rôles l'ouvriraient : c'est le module qui n'est pas offert à l'établissement.
    notifications.erreur(
      t('erreur.module-indisponible.titre'),
      t('garde.module-indisponible.precision'),
      servie(),
    );
  } else {
    notifications.erreur(
      t('garde.non-accessible'),
      t('garde.non-accessible.precision'),
      servie(),
    );
  }
  return routeur.createUrlTree(['/accueil']);
};
