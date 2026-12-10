import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/abandon-de-brouillon.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import {
  LARGEURS,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * US-608 — un brouillon de questionnaire jamais publié s'abandonne; publié, sa version se retire à date.
 * Cas : `abandon-de-brouillon.cas.md`.
 */

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`);
  }
}

async function preparer(page: Page): Promise<string[]> {
  const supprimes: string[] = [];
  await seConnecter(page, 'pilote');
  await simulerLApi(page, { questionnaires: DONNEES.liste });
  for (const brouillon of DONNEES.liste.elements) {
    await page.route(`**/api/questionnaires/${brouillon.code}`, async (route) => {
      if (route.request().method() === 'DELETE') {
        supprimes.push(brouillon.code);
        await route.fulfill({ status: 204, body: '' });
        return;
      }
      await route.fulfill({ json: brouillon });
    });
    await page.route(`**/api/questionnaires/${brouillon.code}/versions`, async (route) => {
      await route.fulfill({ json: brouillon.code === 'DYSPNEE' ? DONNEES.versionsDyspnee : [] });
    });
  }
  await page.goto('/questionnaires');
  return supprimes;
}

test.describe('Abandon du brouillon d’un questionnaire jamais publié (US-608)', () => {
  test('CA-1 à 3 — offert, confirmé dans un dialogue, puis envoyé', async ({ page }) => {
    const supprimes = await preparer(page);
    await page.getByRole('button', { name: /Essai jamais publié/ }).first().click();
    const abandonner = page.getByRole('button', { name: 'Abandonner le brouillon…' });
    await expect(abandonner).toBeVisible();

    await abandonner.click();
    const dialogue = page.getByRole('dialog', { name: 'Abandonner ce brouillon ?' });
    await expect(dialogue).toContainText('ESSAI-1 — Essai jamais publié');
    await expect(dialogue).toContainText('ne se reprend pas');
    await verifierLEtat(page, 'Questionnaires — abandon demandé');
    await dialogue.getByRole('button', { name: 'Garder le brouillon' }).click();
    await expect(dialogue).toBeHidden();
    expect(supprimes).toEqual([]);

    await abandonner.click();
    await dialogue.getByRole('button', { name: 'Abandonner définitivement' }).click();
    await expect(page.getByText(DONNEES.confirmation).first()).toBeVisible();
    expect(supprimes).toEqual(['ESSAI-1']);
    await expect(page.getByRole('region', { name: 'Édition du questionnaire' })).toHaveCount(0);
  });

  test('CA-4 — un questionnaire publié n’offre pas l’abandon de son brouillon', async ({ page }) => {
    await preparer(page);
    await page.getByRole('button', { name: /Essoufflement quotidien/ }).first().click();
    await expect(page.getByRole('region', { name: 'Édition du questionnaire' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Abandonner le brouillon…' })).toHaveCount(0);
  });
});
