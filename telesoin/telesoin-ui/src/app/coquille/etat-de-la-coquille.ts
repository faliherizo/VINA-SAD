import { Injectable, signal } from '@angular/core';

/**
 * Ce qui est déplié dans la coquille : le rail sur écran étroit, le panneau du compte, la recherche plein
 * écran du téléphone (US-568), le panneau des notifications (ADR-0268).
 *
 * <p>Fourni par la coquille elle-même, non à la racine : c'est l'état d'une instance de l'en-tête, partagé
 * entre ses boutons et les panneaux qu'ils commandent, qui vivent ailleurs dans la page pour s'y insérer dans
 * le flux plutôt que de recouvrir le contenu.
 */
@Injectable()
export class EtatDeLaCoquille {
  private readonly menuOuvert = signal(false);
  private readonly compteOuvert = signal(false);
  private readonly rechercheDepliee = signal(false);
  private readonly notificationsOuvertes = signal(false);

  readonly menu = this.menuOuvert.asReadonly();
  readonly compte = this.compteOuvert.asReadonly();
  readonly recherche = this.rechercheDepliee.asReadonly();
  readonly notifications = this.notificationsOuvertes.asReadonly();

  /** Un seul panneau à la fois : deux panneaux ouverts poussent le contenu deux fois plus bas. */
  basculerLeMenu(): void {
    const ouvrir = !this.menuOuvert();
    this.fermerTout();
    this.menuOuvert.set(ouvrir);
  }

  basculerLeCompte(): void {
    const ouvrir = !this.compteOuvert();
    this.fermerTout();
    this.compteOuvert.set(ouvrir);
  }

  basculerLesNotifications(): void {
    const ouvrir = !this.notificationsOuvertes();
    this.fermerTout();
    this.notificationsOuvertes.set(ouvrir);
  }

  deplierLaRecherche(): void {
    this.fermerTout();
    this.rechercheDepliee.set(true);
  }

  replierLaRecherche(): void {
    this.rechercheDepliee.set(false);
  }

  fermerTout(): void {
    this.menuOuvert.set(false);
    this.compteOuvert.set(false);
    this.rechercheDepliee.set(false);
    this.notificationsOuvertes.set(false);
  }
}
