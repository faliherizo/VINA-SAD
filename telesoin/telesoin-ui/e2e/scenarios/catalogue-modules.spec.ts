import { expect, test } from '@playwright/test';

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
 * SA-03 — catalogue des modules (US-103).
 *
 * <p>Ce qui est vérifié : l'exploitant voit ce que la version sait offrir, sous des libellés et non
 * des clés; un module retiré reste visible et daté; rien ne s'y modifie; personne d'autre n'y entre.
 */
test.describe('Catalogue des modules (SA-03)', () => {
  test("présente chaque module, ses dépendances sous leur libellé, et les retraits datés", async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation/modules');

    await expect(page.getByRole('heading', { name: 'Catalogue des modules', level: 1 })).toBeVisible();
    const identite = page.getByRole('row', { name: /Identité et accès/ });
    await expect(identite.getByRole('rowheader')).toContainText('identite');
    await expect(identite, 'la dépendance est nommée par son libellé').toContainText('Socle de la plateforme');
    await expect(identite).toContainText('Socle, toujours actif');

    await expect(page.getByRole('row', { name: /^Socle de la plateforme/ })).toContainText('Aucun module');
    await expect(page.getByRole('row', { name: /Télésurveillance/ })).toContainText(
      'Activable par établissement',
    );

    const retire = page.getByRole('row', { name: /ancien-module/ });
    await expect(retire).toContainText('Retiré');
    await expect(retire, 'une dépendance absente du catalogue reste lisible, sous sa clé').toContainText('usager');
  });

  test("est en lecture seule : ni champ ni bouton d'action dans le catalogue", async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation/modules');
    await expect(page.getByRole('table')).toBeVisible();

    const catalogue = page.locator('section[aria-labelledby="titre-catalogue"]');
    await expect(catalogue.getByRole('button')).toHaveCount(0);
    await expect(catalogue.getByRole('textbox')).toHaveCount(0);
  });

  test("s'atteint par la navigation de l'exploitant", async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation');

    const navigation = page.getByRole('navigation', { name: 'Navigation principale' });
    await navigation.getByRole('link', { name: 'Administration', exact: true }).click();
    await navigation.getByRole('link', { name: /Catalogue des modules/ }).click();
    await expect(page).toHaveURL(/\/exploitation\/modules/);
  });

  for (const compte of ['administration', 'intervenant', 'usager'] as const) {
    test(`reste fermé à « ${compte} »`, async ({ page }) => {
      await seConnecter(page, compte);
      await simulerLApi(page);
      await page.goto('/exploitation/modules');

      await expect(page).not.toHaveURL(/\/exploitation\/modules/);
    });
  }

  test('affiche un état explicite si le catalogue ne répond pas', async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.route('**/api/exploitation/modules', (route) => route.fulfill({ status: 503, body: '' }));
    await page.goto('/exploitation/modules');

    await expect(page.getByText('Catalogue indisponible.')).toBeVisible();
    await verifierLAccessibilite(page, 'catalogue des modules — indisponible');
  });

  test("respecte l'accessibilité SGQRI 008 3.0 / WCAG 2.2 AA", async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation/modules');
    await expect(page.getByRole('table')).toBeVisible();

    await verifierLAccessibilite(page, 'catalogue des modules');
  });

  for (const { nom, largeur, hauteur } of LARGEURS) {
    test(`tient sans débordement ni recouvrement — ${nom} (${largeur} px)`, async ({ page }) => {
      await page.setViewportSize({ width: largeur, height: hauteur });
      await seConnecter(page, 'exploitation');
      await simulerLApi(page);
      await page.goto('/exploitation/modules');
      await expect(page.getByRole('table')).toBeVisible();

      const ecran = `catalogue des modules à ${largeur} px`;
      await verifierAucunDebordement(page, ecran);
      await verifierAucunRecouvrementGeneral(page, ecran);
      await verifierAucunTexteRecouvert(page, ecran);
      await verifierLesCibles(page, ecran);
    });
  }
});
