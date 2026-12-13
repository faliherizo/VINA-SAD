import { Page } from '@playwright/test';

import DONNEES from '../donnees/demandes-d-acces-au-portail.json' with { type: 'json' };

/** Un geste reçu par le double : son adresse et son corps, pour l'examen du scénario. */
export interface GesteRecu {
  readonly adresse: string;
  readonly corps: unknown;
}

export interface OptionsDeLaFile {
  readonly demandes?: readonly (typeof DONNEES.demandes)[number][];
  /** Un refus à rendre à l'acceptation (fiche sans courriel, compte déjà ouvert…). */
  readonly refusDAcceptation?: unknown;
}

/**
 * La file des demandes d'accès au portail (US-650) : `GET /api/demandes-d-acces/file`, paginée par dix, et les deux
 * gestes qui en retirent une demande — l'acceptation et le rejet. Les gestes reçus sont rendus au scénario.
 */
export async function simulerLesDemandesDAcces(page: Page, options: OptionsDeLaFile = {}): Promise<GesteRecu[]> {
  const file = [...(options.demandes ?? DONNEES.demandes)];
  const gestes: GesteRecu[] = [];
  await page.route('**/api/demandes-d-acces/file?*', async (route) => {
    const parametres = new URL(route.request().url()).searchParams;
    const numeroPage = Number(parametres.get('page') ?? 0);
    const taille = Number(parametres.get('taille') ?? 10);
    const elements = file.slice(numeroPage * taille, (numeroPage + 1) * taille);
    await route.fulfill({ json: { elements, numeroPage, taillePage: taille, total: file.length } });
  });
  await page.route(/\/api\/demandes-d-acces\/[^/]+\/(acceptation|rejet)$/, async (route) => {
    const adresse = new URL(route.request().url()).pathname;
    gestes.push({ adresse, corps: route.request().postDataJSON() });
    if (adresse.endsWith('/acceptation') && options.refusDAcceptation) {
      await route.fulfill({ status: 422, contentType: 'application/problem+json', json: options.refusDAcceptation });
      return;
    }
    file.splice(file.findIndex((demande) => adresse.includes(demande.identifiant)), 1);
    await route.fulfill({ status: 204 });
  });
  return gestes;
}
