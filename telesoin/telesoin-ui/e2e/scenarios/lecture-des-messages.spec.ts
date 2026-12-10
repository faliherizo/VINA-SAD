import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/lecture-des-messages.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

/**
 * Lecture d'un fil (lecture-des-messages.cas.md) : un message affiché est un message lu, et le décompte de l'en-tête
 * tombe aussitôt, sans attendre le relevé suivant.
 */

/** Le serveur simulé tient l'état des lectures; rend les identifiants dont la lecture a été consignée. */
async function simulerLeFil(page: Page): Promise<string[]> {
  const messages = DONNEES.messages.map((message) => ({ ...message }));
  const consignees: string[] = [];
  await page.route('**/api/communication/usagers/*/messages**', async (route) => {
    if (route.request().method() !== 'GET') {
      await route.fallback();
      return;
    }
    await route.fulfill({ json: { elements: messages, numeroPage: 0, taillePage: 20, total: messages.length } });
  });
  await page.route('**/api/communication/messages/*/lecture', async (route) => {
    const identifiant = new URL(route.request().url()).pathname.split('/').at(-2)!;
    consignees.push(identifiant);
    messages.filter((message) => message.identifiant === identifiant).forEach((message) => (message.lu = true));
    await route.fulfill({ status: 204 });
  });
  await page.route('**/api/communication/mes-conversations', async (route) => {
    const nonLus = messages.filter((message) => !message.lu && message.auteur !== DONNEES.intervenante).length;
    await route.fulfill({
      json: {
        messagesNonLus: nonLus,
        conversationsAvecDuNonLu: nonLus > 0 ? 1 : 0,
        conversations: [{
          usager: DONNEES.usager, nomAffichage: DONNEES.nomUsager, messagesNonLus: nonLus,
          dernierMessageA: DONNEES.messages[1].envoyeA, dernierAuteur: DONNEES.intervenante,
          nomDernierAuteur: DONNEES.messages[1].nomAuteur, apercu: DONNEES.messages[1].contenu,
        }],
      },
    });
  });
  return consignees;
}

test.describe('Lecture d’un fil de la messagerie', () => {
  test('CL-1 à CL-3 — le message reçu affiché est lu, et la pastille disparaît aussitôt', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    const consignees = await simulerLeFil(page);
    await page.goto('/messagerie');

    await expect(page.getByRole('link', { name: DONNEES.indicateurAvant })).toBeVisible();
    await verifierLAccessibilite(page, 'Messagerie — un message non lu');

    await page.locator('ts-messagerie .fil').filter({ hasText: DONNEES.nomUsager }).first().click();
    await expect(page.getByText(DONNEES.messages[0].contenu)).toBeVisible();

    // Bien avant le relevé d'une minute : la lecture consignée relève le compte.
    await expect(page.getByRole('link', { name: DONNEES.indicateurApres })).toBeVisible({ timeout: 5_000 });
    expect(consignees).toEqual(['m-recu']);
    await expect(page.getByRole('button', { name: /^Marquer comme lu/ })).toHaveCount(0);
    await verifierLAccessibilite(page, 'Messagerie — fil lu');
  });

  test('CL-4 — le pilote qui parcourt le fil ne l’efface pas pour l’équipe', async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    const consignees = await simulerLeFil(page);
    await page.goto('/messagerie');
    await page.locator('ts-messagerie .fil').filter({ hasText: DONNEES.nomUsager }).first().click();
    await expect(page.getByText(DONNEES.messages[0].contenu)).toBeVisible();
    await page.waitForTimeout(1_000);
    expect(consignees).toEqual([]);
  });
});
