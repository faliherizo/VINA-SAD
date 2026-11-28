import { Page, test } from '@playwright/test';

import DONNEES from '../donnees/signature-personnelle-vinasign.json' with { type: 'json' };

/**
 * Signature personnelle dans VinaSign, simulée (critère 4.8, US-496, ADR-0126) : l'API de signature de Télésoin, et
 * l'écran du signataire servi sur l'origine configurée — une page qui émet les avis du contrat VS-055 à la page
 * parente, à son origine exacte. Données : `donnees/signature-personnelle-vinasign.json`. Partagée par
 * `scenarios/signature-personnelle-vinasign.spec.ts` et la campagne des exigences (EF-4.8-6).
 */

export interface Echanges { ouvertures: unknown[]; conclusions: number; annulations: number; preuveFraiche: boolean }

/** L'écran du signataire simulé : deux boutons qui émettent « signed » ou « declined » à l'origine parente. */
function ecranDuSignataire(origineParente: string): string {
  return `<!doctype html><html lang="fr"><head><meta charset="utf-8"><title>VinaSign</title></head><body>
    <main><h1>Signer le document</h1>
    <button id="signer" type="button" style="min-height:44px">Signer</button>
    <button id="refuser" type="button" style="min-height:44px">Refuser</button></main>
    <script>
      const parent_ = window.parent;
      parent_.postMessage({ source: 'vinasign', avis: 'ready' }, ${JSON.stringify(origineParente)});
      document.getElementById('signer').onclick = () =>
        parent_.postMessage({ source: 'vinasign', avis: 'signed' }, ${JSON.stringify(origineParente)});
      document.getElementById('refuser').onclick = () =>
        parent_.postMessage({ source: 'vinasign', avis: 'declined' }, ${JSON.stringify(origineParente)});
    </script></body></html>`;
}

export async function simulerVinaSign(page: Page, echanges: Echanges): Promise<void> {
  const origineParente = new URL(test.info().project.use.baseURL ?? 'http://localhost:4200').origin;
  await page.route(`${DONNEES.origine}/**`, (route) => route.fulfill({ contentType: 'text/html',
    body: ecranDuSignataire(origineParente) }));
  let signe = false;
  await page.route('**/api/session/reauthentification', async (route) => {
    echanges.preuveFraiche = true;
    await route.fulfill({ status: 204, body: '' });
  });
  await page.route('**/api/signatures/usagers/**', async (route) => {
    const url = new URL(route.request().url());
    const document = url.pathname.split('/documents/')[1]?.split('/')[1] ?? DONNEES.document;
    const vue = { ...DONNEES.aSigner, document, ...(signe ? DONNEES.signe : {}) };
    if (route.request().method() === 'GET') {
      await route.fulfill({ json: url.pathname.endsWith('/verification') ? DONNEES.verification : vue });
      return;
    }
    if (url.pathname.endsWith('/signature-personnelle')) {
      if (!echanges.preuveFraiche) {
        await route.fulfill({ status: 403, headers: { 'X-Telesoin-Session': 'reauthentification-exigee',
          'Access-Control-Expose-Headers': 'X-Telesoin-Session' },
          json: { code: 'reauthentification-exigee', detail: 'Chaque signature exige de confirmer votre identité.' } });
        return;
      }
      echanges.preuveFraiche = false;
      echanges.ouvertures.push(route.request().postDataJSON());
      await route.fulfill({ status: 201, json: { enveloppe: DONNEES.enveloppe, etape: 'SIGNATURE',
        adresse: `${DONNEES.origine}/integre/jeton-essai`, origine: DONNEES.origine, expireLe: '2099-01-01T00:05:00Z' } });
      return;
    }
    if (url.pathname.endsWith('/conclusion')) {
      echanges.conclusions++;
      signe = true;
      await route.fulfill({ json: { ...DONNEES.aSigner, document, ...DONNEES.signe } });
      return;
    }
    echanges.annulations++;
    await route.fulfill({ status: 204, body: '' });
  });
}

