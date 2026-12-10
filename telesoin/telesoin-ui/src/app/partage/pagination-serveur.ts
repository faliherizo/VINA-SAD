import { Signal, computed } from '@angular/core';

import { Page } from './modeles-pagination';
import { LIGNES_PAR_PAGE, RangAffiche, rangsAffiches } from './pagination-locale';

/**
 * Ce que le pied de pagination (`ts-pagination`) lit d'une pagination, qu'elle découpe ce qui est déjà reçu
 * (`PaginationLocale`) ou qu'elle demande chaque page au serveur (`PaginationServeur`).
 */
export interface SourceDePagination {
  readonly total: Signal<number>;
  readonly nombreDePages: Signal<number>;
  /** Rang de la page montrée, à partir de 0. */
  readonly page: Signal<number>;
  readonly premiere: Signal<number>;
  readonly derniere: Signal<number>;
  readonly rangs: Signal<readonly RangAffiche[]>;
  allerA(rang: number): void;
}

/**
 * Pagination d'une liste que le serveur découpe (ADR-0205) : dix lignes par page, comme les tableaux déjà reçus
 * (ADR-0198), et chaque page demandée au serveur plutôt qu'empilée sous la précédente.
 *
 * <p>La page affichée est celle que le serveur a rendue en dernier : le pied ne prétend jamais montrer une page
 * qui n'est pas encore arrivée. Demander la page courante ne relance rien.
 */
export class PaginationServeur<T> implements SourceDePagination {
  readonly total: Signal<number>;
  readonly nombreDePages: Signal<number>;
  readonly page: Signal<number>;
  readonly elements: Signal<readonly T[]>;
  readonly premiere: Signal<number>;
  readonly derniere: Signal<number>;
  readonly rangs: Signal<readonly RangAffiche[]>;

  constructor(
    derniere: Signal<Page<T>>,
    private readonly charger: (rang: number) => Promise<void>,
    readonly taille = LIGNES_PAR_PAGE,
  ) {
    this.total = computed(() => derniere().total);
    this.nombreDePages = computed(() => Math.max(1, Math.ceil(this.total() / taille)));
    this.page = computed(() => derniere().numeroPage);
    this.elements = computed(() => derniere().elements);
    this.premiere = computed(() => (this.total() === 0 ? 0 : this.page() * taille + 1));
    this.derniere = computed(() => Math.min(this.total(), this.page() * taille + this.elements().length));
    this.rangs = computed(() => rangsAffiches(this.page(), this.nombreDePages()));
  }

  allerA(rang: number): void {
    const borne = Math.max(0, Math.min(rang, this.nombreDePages() - 1));
    if (borne !== this.page()) {
      void this.charger(borne);
    }
  }

  /**
   * Relit la page montrée après un geste sur l'une de ses lignes : on reste là où l'on travaillait. Si le geste
   * l'a vidée (la dernière ligne de la dernière page traitée), la dernière page qui reste est montrée.
   */
  async relire(): Promise<void> {
    await this.charger(this.page());
    if (this.elements().length === 0 && this.page() > 0) {
      await this.charger(this.nombreDePages() - 1);
    }
  }
}
