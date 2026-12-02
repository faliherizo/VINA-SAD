import { Injectable, inject, signal } from '@angular/core';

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
  private readonly compte = signal(0);
  private minuterie: ReturnType<typeof setInterval> | null = null;

  readonly nonLus = this.compte.asReadonly();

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

  /** Ce que l'écran des échanges vient de lire. */
  constater(nonLus: number): void {
    this.compte.set(nonLus);
  }

  private async relever(): Promise<void> {
    try {
      this.compte.set((await this.service.discussions(true)).nonLus);
    } catch {
      // Silencieux, comme la messagerie : un refus ou une coupure ne doit pas couvrir l'écran d'avis chaque minute.
    }
  }
}
