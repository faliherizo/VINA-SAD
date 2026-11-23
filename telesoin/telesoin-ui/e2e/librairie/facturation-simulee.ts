import { Page } from '@playwright/test';

import { EESAD } from './partenaires-simules';

/**
 * Facturation des prestataires (lot G2, ADR-0067), simulée : un tarif horaire pour l'EÉSAD; une facture importée dont
 * une ligne concorde et l'autre n'a pas été réalisée; sa décision.
 */
export async function simulerLaFacturation(page: Page): Promise<void> {
  const tarifs = [{ identifiant: 't9000000-0000-4000-8000-000000000001', entente: 'n0000001-0000-4000-8000-000000000001',
    service: 'SOINS_INFIRMIERS', unite: 'HEURE', prixEnCents: 4000, du: '2026-10-01', au: null }];
  const factures: Record<string, unknown>[] = [];

  await page.route(`**/api/facturation/partenaires/${EESAD}/tarifs`, (route) => {
    if (route.request().method() === 'POST') {
      const tarif = { identifiant: `t9000000-0000-4000-8000-00000000000${tarifs.length + 1}`,
        ...(route.request().postDataJSON() as object) } as (typeof tarifs)[number];
      tarifs.push(tarif);
      return route.fulfill({ status: 201, json: tarif });
    }
    return route.fulfill({ json: tarifs });
  });
  await page.route('**/api/facturation/factures**', (route) => {
    const url = new URL(route.request().url());
    const identifiant = url.pathname.split('/').find((partie) => partie.startsWith('f9'));
    if (route.request().method() === 'POST' && url.pathname.endsWith('/decision')) {
      const corps = route.request().postDataJSON() as { issue: string; motif: string | null };
      const facture = factures.find((connue) => connue['identifiant'] === identifiant)!;
      Object.assign(facture, { decision: corps.issue, motif: corps.motif, decideePar: 'pilote.clinique' });
      return route.fulfill({ json: facture });
    }
    if (route.request().method() === 'POST') {
      const corps = route.request().postDataJSON() as { numero: string; du: string; au: string };
      const facture = { identifiant: `f9000000-0000-4000-8000-00000000000${factures.length + 1}`, partenaire: EESAD,
        numero: corps.numero, du: corps.du, au: corps.au, recueLe: '2026-11-24T15:00:00Z', montantEnCents: 14000,
        montantEnEcartEnCents: 8000, lignesEnEcart: 1, lignes: 2, decision: null, motif: null, decideePar: null,
        detail: [
          { rang: 1, nam: 'TREL48531216', jour: '2026-11-18', service: 'SOINS_INFIRMIERS', quantite: '1.5',
            montantEnCents: 6000, montantAttenduEnCents: 6000, ecarts: [], libellesDEcarts: [] },
          { rang: 2, nam: 'TREL48531216', jour: '2026-11-19', service: 'SOINS_INFIRMIERS', quantite: '2',
            montantEnCents: 8000, montantAttenduEnCents: 8000, ecarts: ['NON_REALISE'],
            libellesDEcarts: ['Aucun service réalisé pour cet usager, ce service et ce jour'] }] };
      factures.unshift(facture);
      return route.fulfill({ status: 201, json: facture });
    }
    if (identifiant) {
      return route.fulfill({ json: factures.find((connue) => connue['identifiant'] === identifiant) });
    }
    return route.fulfill({ json: factures });
  });
}
