import { Signal, computed, signal } from '@angular/core';

import type { SourceDePagination } from './pagination-serveur';

/**
 * Pagination d'un tableau dont toutes les lignes sont déjà à l'écran (ADR-0198).
 *
 * <p>Dix lignes par page : au-delà, un tableau ne se lit plus d'un regard sur un téléphone, et c'est la
 * borne que l'on s'est donnée — tout tableau qui peut la dépasser se pagine.
 *
 * <p>Les listes que le serveur découpe déjà (registre, cohorte, tâches, parc…) passent par `PaginationServeur`
 * (ADR-0205) : elles demandent chaque page au serveur. Celle-ci ne découpe que ce qui est déjà reçu.
 *
 * <p>La page demandée est <strong>conservée</strong> quand la source change, et ramenée à la dernière
 * si la source a raccourci. Retirer une ligne de la troisième page doit laisser sur la troisième page,
 * non renvoyer à la première : c'est là que l'on travaillait.
 */
export const LIGNES_PAR_PAGE = 10;

/** Un bouton de page, ou une ellipse entre deux plages de pages; la clé sert au suivi du rendu. */
export interface RangAffiche {
  readonly cle: string;
  readonly rang: number | null;
}

/** Au-delà de sept pages, on montre la première, la dernière, la courante et ses deux voisines. */
const PAGES_MONTREES_SANS_ELLIPSE = 7;

export class PaginationLocale<T> implements SourceDePagination {
  private readonly demandee = signal(0);
  private readonly lignes: Signal<readonly T[]>;

  readonly total: Signal<number>;
  readonly nombreDePages: Signal<number>;
  /** Rang de la page montrée, à partir de 0, toujours dans les bornes. */
  readonly page: Signal<number>;
  readonly elements: Signal<readonly T[]>;
  /** Numéros, à partir de 1, de la première et de la dernière ligne montrées. */
  readonly premiere: Signal<number>;
  readonly derniere: Signal<number>;
  readonly rangs: Signal<readonly RangAffiche[]>;

  constructor(source: () => readonly T[] | null | undefined, readonly taille = LIGNES_PAR_PAGE) {
    this.lignes = computed(() => source() ?? []);
    this.total = computed(() => this.lignes().length);
    this.nombreDePages = computed(() => Math.max(1, Math.ceil(this.total() / taille)));
    this.page = computed(() => Math.min(this.demandee(), this.nombreDePages() - 1));
    this.elements = computed(() => this.lignes().slice(this.page() * taille, (this.page() + 1) * taille));
    this.premiere = computed(() => (this.total() === 0 ? 0 : this.page() * taille + 1));
    this.derniere = computed(() => Math.min(this.total(), (this.page() + 1) * taille));
    this.rangs = computed(() => rangsAffiches(this.page(), this.nombreDePages()));
  }

  allerA(rang: number): void {
    this.demandee.set(Math.max(0, Math.min(rang, this.nombreDePages() - 1)));
  }
}

/** Les pages à proposer, ellipses comprises, pour une page courante et un nombre de pages donnés. */
export function rangsAffiches(courante: number, nombre: number): readonly RangAffiche[] {
  const tous = Array.from({ length: nombre }, (_, rang) => rang);
  const retenus = nombre <= PAGES_MONTREES_SANS_ELLIPSE
    ? tous
    : tous.filter((rang) => rang === 0 || rang === nombre - 1 || Math.abs(rang - courante) <= 1);
  const affiches: RangAffiche[] = [];
  retenus.forEach((rang, index) => {
    if (index > 0 && rang - retenus[index - 1] > 1) {
      affiches.push({ cle: `ellipse-${rang}`, rang: null });
    }
    affiches.push({ cle: `page-${rang}`, rang });
  });
  return affiches;
}
