import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/facturation-des-usagers.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import { GesteRecu, simulerLaFacturationDesUsagers } from '../librairie/facturation-des-usagers-simulee';
import {
  LARGEURS,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/** US-630 (ADR-0250) — le type de suivi court ou long terme, que la facturation lit. Cas : `type-de-suivi.cas.md`. */

const USAGER = '44444444-4444-4444-8444-444444444444';

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, 24);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

async function ouvrir(page: Page): Promise<GesteRecu[]> {
  await seConnecter(page, 'intervenant');
  await simulerLApi(page);
  const gestes = await simulerLaFacturationDesUsagers(page);
  await page.goto(`/usagers/${USAGER}/notes-et-formulaires`);
  await expect(page.getByRole('heading', { level: 3, name: 'Type de suivi : court ou long terme' })).toBeVisible();
  return gestes;
}

test.describe('Type de suivi court ou long terme (US-630)', () => {
  test('CF-1 — sans déclaration, le suivi compte au long terme', async ({ page }) => {
    await ouvrir(page);
    await expect(page.getByText(/Type en vigueur : Long terme/)).toContainText('aucun type déclaré');
    await verifierLEtat(page, 'Type de suivi — par défaut');
  });

  test('CF-2 — déclarer un court terme motivé', async ({ page }) => {
    const gestes = await ouvrir(page);
    await page.getByLabel('Fin prévue (facultatif)').fill(DONNEES.declaration.finPrevue);
    await page.getByLabel('Type imposé').selectOption('COURT_TERME');
    await page.getByLabel(/^Motif \(obligatoire/).fill(DONNEES.declaration.motif);
    await page.getByRole('button', { name: 'Déclarer' }).click();
    await expect(page.getByText('Type de suivi déclaré').first()).toBeVisible();
    await expect(page.getByText(/Type en vigueur : Court terme/)).toBeVisible();
    await expect(page.getByRole('table', { name: /Déclarations du type de suivi/ })).toContainText(DONNEES.declaration.motif);
    expect(gestes.map((geste) => geste.corps)).toEqual([DONNEES.declaration]);
    await verifierLEtat(page, 'Type de suivi — court terme déclaré');
  });
});
