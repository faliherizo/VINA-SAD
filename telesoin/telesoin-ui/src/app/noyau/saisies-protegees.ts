import { DOCUMENT } from '@angular/common';
import { CanDeactivateFn } from '@angular/router';
import { DestroyRef, Injectable, inject } from '@angular/core';

/**
 * Une saisie que l'écran ne veut pas perdre (critère 4.5 du Devis, ADR-0057) : elle sait si quelque chose
 * n'est pas encore enregistré, et demande à la personne ce qu'elle veut faire avant de quitter.
 */
export interface SaisieProtegee {
  aDesModificationsNonEnregistrees(): boolean;
  /** Vrai si l'on peut quitter : enregistré, ou abandon voulu. Faux si la personne reste. */
  confirmerLaSortie(): Promise<boolean>;
}

/**
 * Prévention de la perte de données à la sortie d'un écran.
 *
 * <p>Deux sorties, deux réponses. Une navigation dans l'application passe par la garde de route
 * ({@link gardeDesSaisiesProtegees}), qui laisse la saisie ouvrir son propre dialogue — accessible, à trois
 * choix. Fermer l'onglet ou recharger la page ne laisse au navigateur que son avertissement natif : c'est le
 * seul que la page puisse déclencher à ce moment, et il vaut mieux que rien.
 */
@Injectable({ providedIn: 'root' })
export class SaisiesProtegees {
  private readonly saisies = new Set<SaisieProtegee>();

  constructor() {
    const fenetre = inject(DOCUMENT).defaultView;
    const avertir = (evenement: Event): void => {
      if (this.aDesModificationsNonEnregistrees()) {
        evenement.preventDefault();
      }
    };
    fenetre?.addEventListener('beforeunload', avertir);
    inject(DestroyRef).onDestroy(() => fenetre?.removeEventListener('beforeunload', avertir));
  }

  /** Protège la saisie; rend de quoi lever la protection, quand le composant disparaît. */
  proteger(saisie: SaisieProtegee): () => void {
    this.saisies.add(saisie);
    return () => this.saisies.delete(saisie);
  }

  aDesModificationsNonEnregistrees(): boolean {
    return [...this.saisies].some((saisie) => saisie.aDesModificationsNonEnregistrees());
  }

  /** Chaque saisie non enregistrée confirme, l'une après l'autre; la première qui retient, retient. */
  async confirmerLaSortie(): Promise<boolean> {
    for (const saisie of this.saisies) {
      if (saisie.aDesModificationsNonEnregistrees() && !(await saisie.confirmerLaSortie())) {
        return false;
      }
    }
    return true;
  }
}

/** Garde de route : on ne quitte pas un écran sans avoir décidé du sort d'une saisie non enregistrée. */
export const gardeDesSaisiesProtegees: CanDeactivateFn<unknown> = () => inject(SaisiesProtegees).confirmerLaSortie();
