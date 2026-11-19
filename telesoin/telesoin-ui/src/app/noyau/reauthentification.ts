import { Injectable, computed, signal } from '@angular/core';

/** Où revenir après une réauthentification chez le fournisseur, qui quitte l'application. */
export const CLE_RETOUR_APRES_REAUTHENTIFICATION = 'telesoin.retour-apres-reauthentification';

/**
 * Réauthentification exigée avant une action sensible (devis 18.9, 18.14; ADR-0025).
 *
 * <p>Le serveur refuse l'action tant que la dernière preuve d'identité est trop ancienne;
 * l'intercepteur demande alors ici une confirmation, attend la réponse de la boîte de dialogue, et
 * rejoue l'action si elle a abouti. Une seule demande à la fois : deux actions refusées ensemble
 * ne doivent pas ouvrir deux boîtes.
 */
@Injectable({ providedIn: 'root' })
export class Reauthentification {
  private readonly enAttente = signal<Promise<boolean> | null>(null);
  private conclusion: ((aboutie: boolean) => void) | null = null;

  readonly ouverte = computed(() => this.enAttente() !== null);

  /** Ouvre la boîte (ou rejoint celle déjà ouverte) et rend vrai si l'identité a été confirmée. */
  demander(): Promise<boolean> {
    const courante = this.enAttente();
    if (courante) {
      return courante;
    }
    const promesse = new Promise<boolean>((resoudre) => {
      this.conclusion = resoudre;
    });
    this.enAttente.set(promesse);
    return promesse;
  }

  /** Ferme la boîte : l'action refusée est rejouée si {@code aboutie}, abandonnée sinon. */
  conclure(aboutie: boolean): void {
    const conclusion = this.conclusion;
    this.conclusion = null;
    this.enAttente.set(null);
    conclusion?.(aboutie);
  }
}
