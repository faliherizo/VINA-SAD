import { Page } from '@playwright/test';

/**
 * Doublures propres aux cas du parcours de A à Z, sections 7 à 12
 * (`e2e/exigences/fonctionnelles/parcours-a-z-sections-07-a-12.md`), déclarées après la doublure générale et les
 * simulations nommées de la campagne 7-12 : Playwright retient l'interception la plus récente, et chacune rend la main
 * (`route.fallback()`) pour ce qu'elle ne simule pas.
 */
export const SIMULATIONS_DU_PARCOURS: Readonly<Record<string, (page: Page) => Promise<void>>> = {};
