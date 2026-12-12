import { Injectable, effect, inject, signal, untracked } from '@angular/core';

import { SignalDesCompteurs } from '../../noyau/signal-des-compteurs';
import { ServiceEchangesSecurises } from '../echanges/service-echanges-securises';

/**
 * Le nombre de messages non lus des échanges entre intervenants (ADR-0182), relevé pour la barre (US-580).
 *
 * <p>Relevé en fond, comme la messagerie avec l'usager : la barre doit le connaître sur tout écran, et la colonne
 * des discussions (`GET /api/echanges`) en donne le total sans lire aucun fil. Sa relève vaut accusé de réception :
 * c'est juste, le message est arrivé dans la session de la personne. L'écran des échanges, qui relit plus souvent,
 * y verse aussi ce qu'il constate, pour qu'un fil lu ne laisse pas un compte périmé jusqu'au relevé suivant.
 */
@Injectable({ providedIn: 'root' })
export class ReleveDesEchanges {
  /** Une minute, comme la messagerie : assez pour qu'un message se sache, assez rare pour ne rien coûter. */
  static readonly PERIODE_MS = 60_000;

  private readonly service = inject(ServiceEchangesSecurises);
  private readonly ailleurs = inject(SignalDesCompteurs);
  private readonly compte = signal(0);
  private minuterie: ReturnType<typeof setInterval> | null = null;

  readonly nonLus = this.compte.asReadonly();

  constructor() {
    // Lu dans un autre onglet, ou arrivé pendant l'absence (US-632) : relu au retour, si le relevé tourne.
    effect(() => {
      if (this.ailleurs.relances() > 0 && this.minuterie !== null) {
        untracked(() => void this.relever());
      }
    });
  }

  /** Démarre le relevé; sans effet s'il tourne déjà : deux minuteries doubleraient les requêtes. */
  demarrer(): void {
    if (this.minuterie !== null) {
      return;
    }
    void this.relever();
    this.minuterie = setInterval(() => void this.relever(), ReleveDesEchanges.PERIODE_MS);
  }

  arreter(): void {
    if (this.minuterie !== null) {
      clearInterval(this.minuterie);
      this.minuterie = null;
    }
    this.compte.set(0);
  }

  /**
   * Ce que l'écran des échanges vient de lire. Un compte qui baisse est une lecture : les autres onglets de la
   * personne relisent le leur (US-632).
   */
  constater(nonLus: number): void {
    const baisse = nonLus < this.compte();
    this.compte.set(nonLus);
    if (baisse) {
      this.ailleurs.signaler();
    }
  }

  private async relever(): Promise<void> {
    try {
      this.compte.set((await this.service.discussions(true)).nonLus);
    } catch {
      // Silencieux, comme la messagerie : un refus ou une coupure ne doit pas couvrir l'écran d'avis chaque minute.
    }
  }
}
