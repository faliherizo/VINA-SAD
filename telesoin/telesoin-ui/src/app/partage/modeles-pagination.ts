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

/**
 * Concatène une page à celles déjà chargées — chargement progressif.
 *
 * Le rechargement de la page 0 remplace l'accumulation au lieu de s'y ajouter : c'est ce qui se
 * produit quand l'intervenant change un filtre, et les résultats précédents ne doivent alors pas
 * subsister sous les nouveaux.
 */
export function accumuler<T>(dejaCharges: readonly T[], page: Page<T>): readonly T[] {
  return page.numeroPage === 0 ? page.elements : [...dejaCharges, ...page.elements];
}
