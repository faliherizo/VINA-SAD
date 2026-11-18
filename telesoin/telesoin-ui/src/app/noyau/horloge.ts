import { Injectable } from '@angular/core';

import { jourCivil } from '../partage/dates';

/**
 * L'heure courante, injectée plutôt que lue directement.
 *
 * <p>Un écran qui décide selon la date (« activé aujourd'hui », « échu ») ne se teste à la limite
 * que si le test fixe « aujourd'hui » ; sans cela, il ne peut viser que des dates très éloignées et
 * la limite elle-même reste non éprouvée.
 */
@Injectable({ providedIn: 'root' })
export class Horloge {
  maintenant(): Date {
    return new Date();
  }

  /**
   * Aujourd'hui (« AAAA-MM-JJ »), décalé d'un nombre de jours, au jour civil du navigateur.
   *
   * <p>Pourquoi le navigateur et non l'établissement (DYN-05) : aucune adresse ne rend le fuseau de
   * l'établissement à tous les rôles qui saisissent une date — il n'est lisible que par
   * l'administration des paramètres —, et le personnel travaille dans le fuseau de son
   * établissement. Le défaut corrigé ici était l'UTC, faux chaque soir pour tout le Québec; le
   * serveur reste, lui, juge du jour de l'établissement pour ce qu'il valide.
   */
  aujourdHui(decalageJours = 0): string {
    return jourCivil(this.maintenant(), decalageJours);
  }
}
