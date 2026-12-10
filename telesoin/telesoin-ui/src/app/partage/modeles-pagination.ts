/** Contrat de pagination, en miroir de `Page` et `Pagination` côté domaine. */

export interface Page<T> {
  readonly elements: readonly T[];
  readonly numeroPage: number;
  readonly taillePage: number;
  readonly total: number;
}

export const TAILLE_PAGE_PAR_DEFAUT = 25;

export function pageVide<T>(): Page<T> {
  return { elements: [], numeroPage: 0, taillePage: TAILLE_PAGE_PAR_DEFAUT, total: 0 };
}

export function aUnePageSuivante(page: Page<unknown>): boolean {
  return (page.numeroPage + 1) * page.taillePage < page.total;
}
