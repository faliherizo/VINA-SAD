import { Page, expect, test } from '@playwright/test';

import donnees from '../donnees/second-facteur-des-partenaires.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import { verifierFocusVisible } from '../librairie/espacements-et-focus';
import {
  LARGEURS,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * US-624 — Devis 8.2 et 8.3, addenda no 3 (Q16), ADR-0234 : tout compte de partenaire exige un second facteur. À la
 * première connexion, l'enrôlement est guidé pas à pas et ne se contourne pas : « Continuer » n'existe qu'une fois le
 * facteur actif et les codes de secours notés. Cas : `second-facteur-des-partenaires.cas.md`.
 */

/** Le facteur devient actif à la confirmation d'un code accepté, comme au serveur; un autre code est refusé (422). */
async function simulerLEnrolement(page: Page): Promise<void> {
  let actif = false;
  await page.route('**/api/second-facteur', async (route) => {
    if (route.request().method() === 'GET') {
      await route.fulfill({ json: { configure: actif, actif, codesDeSecoursRestants: actif ? 8 : 0 } });
      return;
    }
    await route.fallback();
  });
  await page.route('**/api/second-facteur/confirmation', async (route) => {
    const { code } = route.request().postDataJSON() as { code: string };
    if (code !== donnees.codeAccepte) {
      await route.fulfill({ status: 422, contentType: 'application/problem+json',
        json: { status: 422, detail: 'Code refusé.' } });
      return;
    }
    actif = true;
    await route.fulfill({ json: donnees.codesDeSecours });
  });
}

async function ouvrir(page: Page): Promise<void> {
  await seConnecter(page, 'partenaire');
  await simulerLApi(page);
  await simulerLEnrolement(page);
  await page.goto('/second-facteur-requis');
  await expect(page.getByRole('heading', { name: donnees.titre, level: 1 })).toBeVisible();
}

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  await verifierFocusVisible(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, donnees.cibleMinimale);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

const continuer = (page: Page) => page.getByRole('button', { name: "Continuer vers l'application" });
const retirer = (page: Page) => page.getByRole('button', { name: 'Retirer le second facteur' });

test.describe('Second facteur obligatoire des partenaires (US-624)', () => {
  test('CE-E1 à CE-E4 — l’enrôlement guidé mène seul à la suite', async ({ page }) => {
    test.slow();
    await ouvrir(page);
    await expect(page.getByText(donnees.obligationDuPartenaire)).toBeVisible();
    const etapes = page.getByRole('region', { name: 'Les étapes' }).getByRole('listitem');
    await expect(etapes).toHaveCount(donnees.etapes.length);
    for (const [rang, debut] of donnees.etapes.entries()) {
      await expect(etapes.nth(rang)).toContainText(debut);
    }
    await expect(continuer(page)).toHaveCount(0);
    await expect(page.getByRole('note')).toContainText(donnees.attente);
    await verifierLEtat(page, 'Second facteur du partenaire — à activer');

    await page.getByRole('button', { name: 'Activer le second facteur' }).click();
    await expect(page.getByLabel('Clé à recopier')).toBeVisible();
    await page.getByLabel(/Code affiché/).fill(donnees.codeRefuse);
    await page.getByRole('button', { name: 'Confirmer' }).click();
    await expect(page.getByRole('alert')).toHaveText(donnees.refus);
    await expect(continuer(page)).toHaveCount(0);
    await verifierLEtat(page, 'Second facteur du partenaire — code refusé');

    await page.getByLabel(/Code affiché/).fill(donnees.codeAccepte);
    await page.getByRole('button', { name: 'Confirmer' }).click();
    await expect(page.getByText(donnees.codesDeSecours[0]!)).toBeVisible();
    await expect(page.getByText(/Le second facteur est actif/)).toBeVisible();
    await expect(continuer(page)).toHaveCount(0);
    await expect(retirer(page)).toHaveCount(0);
    await verifierLEtat(page, 'Second facteur du partenaire — codes de secours');

    await page.getByRole('button', { name: 'Je les ai notés' }).click();
    await expect(continuer(page)).toBeVisible();
    await expect(retirer(page)).toHaveCount(0);
    await verifierLEtat(page, 'Second facteur du partenaire — actif');
  });
});
