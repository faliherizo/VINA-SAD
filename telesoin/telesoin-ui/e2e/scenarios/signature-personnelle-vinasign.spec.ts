import { Locator, Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/signature-personnelle-vinasign.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Critère 4.8 (US-496, ADR-0126) : signature personnelle du professionnel dans VinaSign. L'API est simulée; l'interface
 * du signataire aussi, sur l'origine configurée : une page qui émet les avis du contrat VS-055 à la page parente, à
 * l'origine exacte de celle-ci. Cas : scenarios/signature-personnelle-vinasign.cas.md; données :
 * donnees/signature-personnelle-vinasign.json.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

interface Echanges { ouvertures: unknown[]; conclusions: number; annulations: number; preuveFraiche: boolean }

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

async function simulerVinaSign(page: Page, echanges: Echanges): Promise<void> {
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

async function verifierLEtat(page: Page, ecran: string, cibleMinimale = 44): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, cibleMinimale);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

function panneau(page: Page): Locator {
  return page.getByRole('region', { name: 'Signature' });
}

async function ouvrirLePlan(page: Page, echanges: Echanges): Promise<void> {
  await seConnecter(page, 'intervenant');
  await simulerLApi(page);
  await simulerVinaSign(page, echanges);
  await page.goto('/plans-d-intervention');
  await page.getByRole('button', { name: 'Voir les plans de Boucher, Sophie' }).click();
  await page.getByRole('button', { name: 'Lire le plan PTI — soins de plaie' }).click();
}

async function ouvrirLaFenetre(page: Page): Promise<Locator> {
  await panneau(page).getByRole('button', { name: 'Signer le document' }).click();
  const confirmation = page.getByRole('dialog', { name: 'Confirmez votre identité' });
  await expect(confirmation).toBeVisible();
  await confirmation.getByLabel('Mot de passe').fill('Telesoin2026!');
  await confirmation.getByRole('button', { name: 'Confirmer' }).click();
  const fenetre = page.getByRole('dialog', { name: 'Signer avec VinaSign' });
  await expect(fenetre).toBeVisible();
  return fenetre;
}

test.describe('Signature personnelle dans VinaSign (critère 4.8, ADR-0126)', () => {
  test('CE-E1 à CE-E3, CE-E6 : l’autrice signe dans VinaSign, l’acte est consigné et sa preuve se vérifie', async ({ page }) => {
    test.slow();
    const echanges: Echanges = { ouvertures: [], conclusions: 0, annulations: 0, preuveFraiche: false };
    await ouvrirLePlan(page, echanges);
    await expect(panneau(page)).toContainText(`exige la signature personnelle dans VinaSign (niveau ${DONNEES.niveau})`);
    await verifierLEtat(page, 'Signature personnelle — à signer');

    const fenetre = await ouvrirLaFenetre(page);
    expect(echanges.ouvertures).toEqual([{ etape: 'SIGNATURE' }]);
    const iframe = fenetre.locator('iframe');
    await expect(iframe).toHaveAttribute('title', 'Signature du document dans VinaSign');
    await expect(iframe).toHaveAttribute('src', `${DONNEES.origine}/integre/jeton-essai`);
    await verifierLEtat(page, 'Signature personnelle — fenêtre de VinaSign ouverte');

    await page.frameLocator('iframe[title="Signature du document dans VinaSign"]').getByRole('button', { name: 'Signer' })
      .click();
    await expect(fenetre).toBeHidden();
    expect(echanges.conclusions).toBe(1);
    await expect(panneau(page)).toContainText('Signé — cosignature attendue');
    await verifierLEtat(page, 'Signature personnelle — document signé', 24);

    await panneau(page).getByRole('button', { name: 'Vérifier la signature' }).click();
    await expect(panneau(page)).toContainText(`signé en personne dans VinaSign le 2026-11-26 10:00 (enveloppe ${DONNEES.enveloppe}, `
      + 'niveau renforce, authentification otp + pwd attestée le 2026-11-26 09:59)');
    await verifierLEtat(page, 'Signature personnelle — vérification', 24);
  });

  test('CE-E4 : le signataire refuse; à la fermeture, l’enveloppe est abandonnée et rien n’est consigné', async ({ page }) => {
    test.slow();
    const echanges: Echanges = { ouvertures: [], conclusions: 0, annulations: 0, preuveFraiche: false };
    await ouvrirLePlan(page, echanges);
    const fenetre = await ouvrirLaFenetre(page);
    await page.frameLocator('iframe[title="Signature du document dans VinaSign"]').getByRole('button', { name: 'Refuser' })
      .click();
    await expect(fenetre.getByRole('alert')).toContainText('Vous avez refusé de signer dans VinaSign');
    await verifierLEtat(page, 'Signature personnelle — refus dans VinaSign');
    await fenetre.getByRole('button', { name: 'Fermer' }).click();
    await expect(fenetre).toBeHidden();
    await expect.poll(() => echanges.annulations).toBe(1);
    expect(echanges.conclusions).toBe(0);
    await expect(panneau(page)).toContainText('À signer');
  });

  test('CE-E5 : un avis « signé » venu d’une autre origine est ignoré', async ({ page }) => {
    test.slow();
    const echanges: Echanges = { ouvertures: [], conclusions: 0, annulations: 0, preuveFraiche: false };
    await ouvrirLePlan(page, echanges);
    const fenetre = await ouvrirLaFenetre(page);
    await page.evaluate(() => window.postMessage({ source: 'vinasign', avis: 'signed' }, '*'));
    await page.waitForTimeout(300);
    expect(echanges.conclusions).toBe(0);
    await expect(fenetre).toBeVisible();
  });
});
