import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { EcransOuverts, entreeDuPlan } from './ecrans-ouverts';
import { Notifications } from './notifications';

/**
 * Refuse d'ouvrir un écran d'un module que l'établissement n'offre pas (US-105, FONC-T06).
 *
 * <p>Le menu ne le propose déjà plus; reste l'adresse tapée, le signet, le lien reçu par courriel.
 * Comme les autres gardes, elle ne protège rien — l'API refuse d'elle-même —, mais elle dit
 * pourquoi, au lieu d'ouvrir un écran dont chaque bouton échouerait.
 */
export const gardeEcranOuvert: CanActivateFn = async (_route, etat) => {
  const ecrans = inject(EcransOuverts);
  const routeur = inject(Router);
  const notifications = inject(Notifications);

  const entree = entreeDuPlan(etat.url);
  if (entree === null) {
    return true;
  }
  await ecrans.charger();
  if (ecrans.estOuvert(entree)) {
    return true;
  }
  notifications.erreur(
    'Fonction non offerte à votre établissement',
    "Cet écran appartient à un module qui n'est pas activé pour votre établissement. " +
      'Adressez-vous à la personne qui gère les accès de votre établissement.',
  );
  return routeur.createUrlTree(['/accueil']);
};
