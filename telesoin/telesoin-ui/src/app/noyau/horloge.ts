import { Injectable } from '@angular/core';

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
}
