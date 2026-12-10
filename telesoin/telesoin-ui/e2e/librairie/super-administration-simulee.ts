import { Page } from '@playwright/test';

import DONNEES from '../donnees/super-administration.json' with { type: 'json' };

/**
 * ADR-0204 — l'espace de super-administration de l'établissement, simulé à partir de
 * `donnees/super-administration.json`. Rend la liste des lectures des modules, pour prouver qu'un compte refusé
 * n'en tente aucune.
 */
export async function simulerLaSuperAdministration(page: Page): Promise<string[]> {
  const modules = DONNEES.modules.map((module) => ({ ...module }));
  const lectures: string[] = [];
  await page.route('**/api/etablissement/modules/libelles', (route) => route.fulfill({ json: DONNEES.libelles }));
  await page.route('**/api/etablissement/modules', (route) => {
    lectures.push('modules');
    return route.fulfill({ json: modules });
  });
  await page.route('**/api/etablissement/modules/*/*', async (route) => {
    const [cle, sens] = new URL(route.request().url()).pathname.split('/').slice(-2);
    const module = modules.find((candidat) => candidat.cle === cle)!;
    const requisPar = modules.find((autre) => autre.actif && autre.dependances.includes(cle));
    if (sens === 'desactivation' && requisPar) {
      await route.fulfill({
        status: 422,
        json: { type: 'about:blank', title: 'Règle métier', status: 422, detail: DONNEES.refusRequis },
      });
      return;
    }
    module.actif = sens === 'activation';
    await route.fulfill({ status: 204 });
  });
  await page.route('**/api/soutien/demandes', (route) =>
    route.fulfill({
      json: DONNEES.demandes.map((demande) => ({
        identifiant: demande.numero,
        demandeur: 'admin.capitale',
        categorie: 'ANOMALIE',
        objet: 'Objet de la demande',
        description: 'Description',
        ouvertA: '2026-12-01T10:00:00Z',
        priseEnCharge: { respect: 'EN_COURS' },
        resolution: { respect: 'EN_COURS' },
        faits: [],
        ...demande,
      })),
    }),
  );
  await page.route('**/api/administration/comptes', (route) => route.fulfill({ json: DONNEES.comptes }));
  return lectures;
}
