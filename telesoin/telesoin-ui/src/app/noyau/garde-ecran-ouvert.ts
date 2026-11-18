import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { ContexteUtilisateur } from './contexte-utilisateur';
import { EcransOuverts, entreeDuPlan, rolesDuChemin } from './ecrans-ouverts';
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

  const entree = entreeDuPlan(etat.url);
  if (entree === null) {
    return true;
  }
  await ecrans.charger();
  const servi = ecrans.ouvertParLeServeur(entree);
  const parSesRoles = contexte.possedeUnDes(...rolesDuChemin(entree));
  if (servi === true || (servi === null && parSesRoles)) {
    return true;
  }
  if (servi === false && parSesRoles) {
    // Ses rôles l'ouvriraient : c'est le module qui n'est pas offert à l'établissement.
    notifications.erreur(
      'Fonction non offerte à votre établissement',
      "Cet écran appartient à un module qui n'est pas activé pour votre établissement. " +
        'Adressez-vous à la personne qui gère les accès de votre établissement.',
    );
  } else {
    notifications.erreur(
      'Écran non accessible',
      "Votre habilitation ne permet pas d'ouvrir cet écran. Adressez-vous à la personne qui " +
        'gère les accès de votre établissement.',
    );
  }
  return routeur.createUrlTree(['/accueil']);
};
