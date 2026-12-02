import { DOCUMENT, Injectable, inject, signal } from '@angular/core';

export type Theme = 'clair' | 'sombre' | 'systeme';

/**
 * Le thème de l'interface : celui du système, ou clair, ou sombre, par choix explicite.
 *
 * <p>Sorti de la coquille (US-568) parce que deux endroits le proposent : la barre, tant que personne n'est
 * connecté, et le panneau du compte ensuite. Un seul état, sinon les deux boutons divergent.
 */
@Injectable({ providedIn: 'root' })
export class ThemeDeLInterface {
  private readonly document = inject(DOCUMENT);
  private readonly courant = signal<Theme>('systeme');

  readonly theme = this.courant.asReadonly();

  /** Système, puis clair, puis sombre, puis de nouveau système. */
  changer(): void {
    const suivant: Theme = this.courant() === 'systeme' ? 'clair' : this.courant() === 'clair' ? 'sombre' : 'systeme';
    this.courant.set(suivant);
    const racine = this.document.documentElement;
    if (suivant === 'systeme') {
      racine.removeAttribute('data-theme');
    } else {
      racine.setAttribute('data-theme', suivant);
    }
  }
}
