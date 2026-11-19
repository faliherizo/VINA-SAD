import { Injectable, InjectionToken, inject } from '@angular/core';

/** La fenêtre du navigateur, injectée pour que la sortie de l'application s'éprouve sans la quitter. */
export const FENETRE = new InjectionToken<Pick<Window, 'location'>>('fenêtre du navigateur', {
  providedIn: 'root',
  factory: () => globalThis as unknown as Window,
});

/**
 * Quitte l'application pour le fournisseur d'identités (ADR-0025).
 *
 * <p>Une navigation de page entière, non un appel en arrière-plan : l'authentification se fait sur
 * le site du fournisseur, et une personne doit voir dans sa barre d'adresse chez qui elle saisit
 * son mot de passe. C'est aussi ce qui lui permet de vérifier qu'elle n'est pas sur une imitation.
 */
@Injectable({ providedIn: 'root' })
export class SortieVersLeFournisseur {
  private readonly fenetre = inject(FENETRE);

  vers(adresse: string): void {
    this.fenetre.location.assign(adresse);
  }
}
