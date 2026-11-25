import { Page, expect, test } from '@playwright/test';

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
 * Clés de chiffrement d'un établissement (Devis 16.10, 22.4; ADR-0060) : l'exploitant lit le registre du cycle de vie
 * de la clé maîtresse — jamais la clé — et la fait pivoter, avec un motif. Chaque état est contrôlé par axe-core
 * (SGQRI 008 3.0 / WCAG 2.2 AA), sans débordement ni recouvrement, aux quatre largeurs de référence.
 */
const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
];

/** Les messages de la coquille sont éprouvés par leurs propres scénarios : on les ferme avant de mesurer. */
async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
  await expect(fermer).toHaveCount(0);
}

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await fermerLesMessages(page);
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

test.describe('Clés de chiffrement (Devis 16.10, ADR-0060)', () => {
  test('l’exploitant lit le registre de la clé, la fait pivoter avec un motif, et rend le focus en fermant', async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation');

    await page.getByRole('button', { name: /^Clés — SQ-CN/ }).click();
    const panneau = page.locator('#panneau-cles');
    await expect(panneau.getByRole('heading', { name: 'Clés de chiffrement — SQ-CN' })).toBeFocused();
    const registre = panneau.getByRole('list', { name: 'Cycle de vie de la clé de SQ-CN' });
    await expect(registre).toContainText('Générée');
    await expect(registre).toContainText('telesoin-sq-cn');
    await expect(panneau.getByRole('button', { name: 'Faire pivoter la clé' })).toBeDisabled();
    await verifierLEtat(page, 'Clés — registre');

    await panneau.getByLabel('Motif de la rotation').fill('Rotation annuelle');
    await panneau.getByRole('button', { name: 'Faire pivoter la clé' }).click();
    await expect(registre.getByRole('listitem')).toHaveCount(2);
    await expect(registre).toContainText('Pivotée');
    await expect(registre).toContainText('Rotation annuelle');
    await verifierLEtat(page, 'Clés — après rotation');

    await panneau.getByRole('button', { name: /^Fermer/ }).click();
    await expect(page.locator('#panneau-cles')).toHaveCount(0);
    await expect(page.getByRole('button', { name: /^Clés — SQ-CN/ })).toBeFocused();
  });

  test('l’exploitant renouvelle le sel de pseudonymisation avec un motif (ADR-0101)', async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page, { selDePseudonymisation: true });
    await page.goto('/exploitation');

    await page.getByRole('button', { name: /^Clés — SQ-CN/ }).click();
    const panneau = page.locator('#panneau-cles');
    const registre = panneau.getByRole('list', { name: 'Cycle de vie de la clé de SQ-CN' });
    await expect(registre).toContainText('Sel de pseudonymisation généré');
    const renouveler = panneau.getByRole('button', { name: 'Renouveler le sel de pseudonymisation' });
    await expect(renouveler).toBeDisabled();
    await verifierLEtat(page, 'Clés — sel de pseudonymisation');

    await panneau.getByLabel('Motif du renouvellement du sel').fill('Nouvelle phase d’évaluation');
    await renouveler.click();
    await expect(registre).toContainText('Sel de pseudonymisation renouvelé');
    await expect(registre).toContainText('sel-v2');
    await verifierLEtat(page, 'Clés — sel renouvelé');
  });
});
