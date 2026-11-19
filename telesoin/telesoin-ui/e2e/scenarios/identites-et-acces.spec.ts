import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

/**
 * Identités et accès (devis 18.1, 18.3, 18.5, 18.9, 18.12; ADR-0025) : ce que voient l'exploitant
 * qui déclare le fournisseur d'un établissement, la personne dont le second facteur est imposé, et
 * celle à qui une action sensible demande de confirmer son identité.
 *
 * <p>Chaque état est contrôlé par axe-core (SGQRI 008 3.0 / WCAG 2.2 AA) : panneau ouvert,
 * inventaire rempli, écran d'enrôlement, boîte de confirmation ouverte et en échec.
 */
test.describe('Identités et accès', () => {
  test('l’exploitant déclare le fournisseur d’un établissement, référence du secret seulement', async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation');
    await page.getByRole('button', { name: /^Identités — SQ-CN/ }).click();
    const panneau = page.locator('#panneau-identites');
    await expect(panneau.getByRole('heading', { name: 'Identités et accès — SQ-CN' })).toBeFocused();
    await expect(panneau).toContainText('Aucun fournisseur');
    await verifierLAccessibilite(page, 'Identités — panneau vide');

    await panneau.getByLabel('Libellé du bouton de connexion').fill('Entra ID du CIUSSS');
    await panneau.getByLabel('Émetteur (issuer)').fill('https://login.microsoftonline.com/locataire/v2.0');
    await panneau.getByLabel('Identifiant du client').fill('telesoin');
    await panneau.getByLabel('Référence du secret').fill('env:OIDC_SQ_CN');
    await panneau.getByRole('button', { name: 'Enregistrer le fournisseur' }).click();
    await expect(panneau).toContainText('fourni au serveur');

    await panneau.getByLabel('Identifiant du compte').fill('adm.urgence');
    await panneau.getByLabel('Justification').fill('Bris de glace — procédure PAM');
    await panneau.getByLabel('À revoir avant (au plus un an)').fill('2027-02-01');
    await panneau.getByRole('button', { name: "Autoriser l'accès local" }).click();
    await expect(panneau.getByRole('cell', { name: 'adm.urgence', exact: true })).toBeVisible();
    await verifierLAccessibilite(page, 'Identités — fournisseur et inventaire');

    await panneau.getByRole('button', { name: "Retirer l'accès local de adm.urgence" }).click();
    await expect(panneau).toContainText('Aucun accès local autorisé');
  });

  test('second facteur imposé : un écran qui ne propose que son activation', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/second-facteur-requis');
    await expect(page.getByRole('heading', { name: 'Activez votre second facteur' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Activer le second facteur' })).toBeVisible();
    await verifierLAccessibilite(page, 'Second facteur requis');
  });

  test('action sensible : la confirmation d’identité s’ouvre, puis l’action est rejouée', async ({ page }) => {
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    let tentatives = 0;
    await page.route('**/api/administration/parametres/identite/**', async (route) => {
      tentatives++;
      if (tentatives === 1) {
        await route.fulfill({
          status: 403,
          headers: { 'X-Telesoin-Session': 'reauthentification-exigee', 'Access-Control-Expose-Headers': 'X-Telesoin-Session' },
          json: { code: 'reauthentification-exigee', detail: 'Cette action exige de confirmer votre identité.' },
        });
        return;
      }
      await route.fulfill({ json: { cle: 'x', valeur: '16', effectifDu: '2026-11-18', auteur: 'adm', saisieA: '2026-11-18T14:00:00Z' } });
    });
    let confirmations = 0;
    await page.route('**/api/session/reauthentification', async (route) => {
      confirmations++;
      await route.fulfill(confirmations === 1
        ? { status: 401, json: { detail: 'Identifiant ou mot de passe incorrect.' } }
        : { status: 204, body: '' });
    });

    await page.goto('/parametres');
    await page.locator('input[type=number]').first().fill('16');
    await page.getByRole('button', { name: /Fixer/ }).first().click();
    const boite = page.getByRole('dialog', { name: 'Confirmez votre identité' });
    await expect(boite).toBeVisible();
    await verifierLAccessibilite(page, 'Confirmation d’identité — ouverte');

    await boite.getByLabel('Mot de passe').fill('faux');
    await boite.getByRole('button', { name: 'Confirmer' }).click();
    await expect(boite.getByRole('alert')).toContainText('incorrect');
    await verifierLAccessibilite(page, 'Confirmation d’identité — en échec');

    await boite.getByLabel('Mot de passe').fill('Telesoin2026!');
    await boite.getByRole('button', { name: 'Confirmer' }).click();
    await expect(boite).toBeHidden();
    expect(tentatives).toBe(2);
  });
});
