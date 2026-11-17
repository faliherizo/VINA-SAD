import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { ContexteUtilisateur } from './contexte-utilisateur';

/**
 * Conduit à la connexion tout accès sans identité.
 *
 * <p>Cette garde ne protège <strong>rien</strong>, et il faut le dire : le serveur refuse déjà
 * chaque requête sans identité, et c'est lui qui décide. Elle évite seulement qu'un visiteur non
 * connecté se retrouve devant une application dont tous les écrans répondent en erreur — ce qui
 * ressemble à une panne bien plus qu'à un refus.
 *
 * <p>La distinction compte : une garde côté navigateur se contourne depuis la console. La croire
 * protectrice conduirait à relâcher la vérification là où elle a lieu réellement.
 */
export const gardeAuthentification: CanActivateFn = () => {
  const contexte = inject(ContexteUtilisateur);
  const routeur = inject(Router);

  return contexte.estAuthentifie() ? true : routeur.createUrlTree(['/connexion']);
};
