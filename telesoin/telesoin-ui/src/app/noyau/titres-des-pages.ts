import { Injectable, effect, inject, signal } from '@angular/core';
import { Title } from '@angular/platform-browser';
import { RouterStateSnapshot, TitleStrategy } from '@angular/router';

import { libellesDeLEcran } from './libelles';
import { LIBELLES_DES_TITRES } from './libelles-des-titres';

const PRODUIT = ' — VINA TÉLÉSOIN';

const CLES = new Map(
  Object.entries(LIBELLES_DES_TITRES).map(([cle, livre]) => [livre, cle as keyof typeof LIBELLES_DES_TITRES]),
);

/** La clé d'un titre déclaré par une route, nom du produit retiré; rien s'il n'est pas au fichier de référence. */
export function cleDuTitre(titre: string): keyof typeof LIBELLES_DES_TITRES | undefined {
  return CLES.get((titre.endsWith(PRODUIT) ? titre.slice(0, -PRODUIT.length) : titre) as never);
}

/**
 * Le titre de l'onglet, dans la langue que la page annonce (WCAG 2.4.2 et 3.1.1, ADR-0108). Il suit un
 * changement de langue sans navigation.
 */
@Injectable({ providedIn: 'root' })
export class TitresDesPages extends TitleStrategy {
  private readonly t = libellesDeLEcran(LIBELLES_DES_TITRES, { annonce: false });
  private readonly titre = inject(Title);
  private readonly declare = signal<string | undefined>(undefined);

  constructor() {
    super();
    effect(() => {
      const declare = this.declare();
      if (declare !== undefined) this.titre.setTitle(this.traduire(declare));
    });
  }

  override updateTitle(etat: RouterStateSnapshot): void {
    const titre = this.buildTitle(etat);
    if (titre !== undefined) this.declare.set(titre);
  }

  private traduire(declare: string): string {
    const cle = cleDuTitre(declare);
    if (cle === undefined) return declare;
    return this.t(cle) + (declare.endsWith(PRODUIT) ? PRODUIT : '');
  }
}
