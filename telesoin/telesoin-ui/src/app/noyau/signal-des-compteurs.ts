import { DOCUMENT } from '@angular/common';
import { DestroyRef, Injectable, inject, signal } from '@angular/core';

/** Nom du canal partagé par les onglets de la même origine. */
export const CANAL_DES_COMPTEURS = 'telesoin.compteurs';

/**
 * Le signal qu'un compte de la barre a pu changer ailleurs (US-632) : dans un autre onglet de la même personne, ou sur
 * un autre appareil pendant que celui-ci était caché.
 *
 * <p>Chaque relevé de la barre (messagerie, échanges, tâches) tourne à la minute. Sans ce relais, une tâche ouverte ou
 * un fil lu dans un onglet laissait l'autre afficher l'ancien compte jusqu'à son relevé suivant, et un téléphone qui
 * venait de tout lire retrouvait, au retour sur le poste, une pastille déjà traitée. Deux sources relancent donc les
 * relevés :
 *
 * <ul>
 *   <li>le <strong>canal entre onglets</strong> ({@code BroadcastChannel}) : l'onglet qui lit le dit, les autres relisent
 *       aussitôt. Le canal ne transporte aucune donnée — ni nombre, ni identifiant —, seulement l'invitation à relire;
 *       chaque onglet tient sa vérité du serveur;</li>
 *   <li>le <strong>retour sur l'onglet</strong> ({@code visibilitychange}) : ce qui a été lu sur un autre appareil, ou
 *       ce qui est arrivé pendant l'absence, se voit dès que la personne revient.</li>
 * </ul>
 *
 * <p>L'onglet qui lit relit ses propres comptes par sa voie habituelle : le canal ne renvoie pas un message à
 * l'objet qui l'a posté.
 */
@Injectable({ providedIn: 'root' })
export class SignalDesCompteurs {
  private readonly compte = signal(0);
  private readonly document = inject(DOCUMENT);
  private readonly canal = typeof BroadcastChannel === 'undefined' ? null : new BroadcastChannel(CANAL_DES_COMPTEURS);

  /** Change à chaque invitation à relire venue d'ailleurs; qui tient un compte le relève alors. */
  readonly relances = this.compte.asReadonly();

  private readonly auRetour = (): void => {
    if (this.document.visibilityState === 'visible') {
      this.relancer();
    }
  };

  private readonly duCanal = (): void => this.relancer();

  constructor() {
    this.canal?.addEventListener('message', this.duCanal);
    this.document.addEventListener('visibilitychange', this.auRetour);
    inject(DestroyRef).onDestroy(() => {
      this.canal?.close();
      this.document.removeEventListener('visibilitychange', this.auRetour);
    });
  }

  /** Une lecture vient d'avoir lieu ici : les autres onglets relisent leurs comptes. */
  signaler(): void {
    this.canal?.postMessage('relire');
  }

  private relancer(): void {
    this.compte.update((nombre) => nombre + 1);
  }
}
