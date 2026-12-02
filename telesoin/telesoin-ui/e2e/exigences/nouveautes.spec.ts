import { expect, Page, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import { ouvrirLePanneauDuCompte } from '../librairie/coquille';
import {
  LARGEURS,
  deployerLesMenus,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';
import donnees from './donnees/nouveautes.json' with { type: 'json' };

const { nouveautes, versionSansDepot } = donnees;

/**
 * FONC-S12 — mises à jour sans retrait de fonction (Contrat 10.17, 10.21, 13.03 d).
 *
 * <p>Ce qui est éprouvé de bout en bout : tout compte, du domicile à l'exploitation, trouve
 * « Nouveautés » dans le panneau du compte et y lit la version en service et les notes de livraison, chacune avec
 * son commit et ses exigences; un commit inconnu est dit tel, jamais deviné. Ce qui ne l'est pas ici :
 * la version lue de la construction (NouveautesParHttpTest), la fidélité des notes à l'historique git
 * (NotesDeLivraisonFidelesALHistoriqueTest), et l'absence de retrait sans décision
 * (FonctionsOffertesArchitectureTest, telesoin-api/fonctions-offertes.txt).
 */
test.describe('FONC-S12 — nouveautés', () => {
  async function ouvrirParLeMenu(page: Page, compte: NomDeCompte): Promise<void> {
    await seConnecter(page, compte);
    await simulerLApi(page);
    await page.goto('/accueil');
    // « Nouveautés » se range au panneau du compte : on vient la lire, non y travailler (US-568).
    const panneau = await ouvrirLePanneauDuCompte(page);
    await panneau.getByRole('link', { name: /Nouveautés/ }).click();
    await expect(page).toHaveURL(/\/nouveautes$/);
    await expect(page.getByRole('heading', { name: 'Nouveautés', level: 1 })).toBeVisible();
  }

  test('l’usager lit la version en service et les notes, la plus récente d’abord', async ({ page }) => {
    await ouvrirParLeMenu(page, 'usager');

    const version = page.getByRole('region', { name: 'Version en service' });
    await expect(version.getByText(nouveautes.version.numero)).toBeVisible();
    await expect(version.getByText(nouveautes.version.commit)).toBeVisible();
    await expect(page.getByRole('status').filter({ hasText: 'Version' }))
      .toHaveText(`Version ${nouveautes.version.numero}, ${nouveautes.notes.length} notes de livraison, 1 note de version.`);

    const notes = page.getByRole('region', { name: 'Notes de livraison' }).locator('li.note');
    await expect(notes).toHaveCount(nouveautes.notes.length);
    for (const [rang, note] of nouveautes.notes.entries()) {
      await expect(notes.nth(rang)).toContainText(note.titre);
      await expect(notes.nth(rang)).toContainText(note.commit);
      await expect(notes.nth(rang).getByRole('list', { name: 'Exigences livrées' })).toContainText(note.references[0]!);
    }
    await verifierLAccessibilite(page, 'FONC-S12 — nouveautés (usager)');
  });

  for (const compte of ['intervenant', 'magasinier', 'administration', 'exploitation'] as const) {
    test(`ouvert à tout compte — ${compte}`, async ({ page }) => {
      await ouvrirParLeMenu(page, compte);
      await expect(page.getByText(nouveautes.notes[0]!.titre)).toBeVisible();
    });
  }

  test('un commit et une date inconnus sont dits tels, non devinés', async ({ page }) => {
    await seConnecter(page, 'proche');
    await simulerLApi(page);
    await page.route('**/api/nouveautes', async (route) => {
      await route.fulfill({ json: { version: versionSansDepot, notes: nouveautes.notes } });
    });
    await page.goto('/nouveautes');

    const version = page.getByRole('region', { name: 'Version en service' });
    await expect(version.getByText('Inconnu : construite hors du dépôt git')).toBeVisible();
    await expect(version.locator('time')).toHaveCount(0);
    await verifierLAccessibilite(page, 'FONC-S12 — version sans commit connu');
  });

  test('une panne du serveur est dite, sans écran vide', async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.route('**/api/nouveautes', async (route) => {
      await route.fulfill({ status: 503, json: { title: 'Indisponible' } });
    });
    await page.goto('/nouveautes');

    await expect(page.getByText('Les nouveautés sont indisponibles pour le moment.').first()).toBeVisible();
    await verifierLAccessibilite(page, 'FONC-S12 — nouveautés indisponibles');
  });

  test('sans session, l’écran renvoie à la connexion', async ({ page }) => {
    await simulerLApi(page);
    await page.goto('/nouveautes');

    await expect(page).toHaveURL(/\/connexion/);
  });

  for (const { nom, largeur, hauteur } of LARGEURS) {
    test(`sans débordement ni recouvrement, menus déployés — ${nom} (${largeur} px)`, async ({ page }) => {
      await page.setViewportSize({ width: largeur, height: hauteur });
      for (const compte of ['usager', 'pilote'] as const) {
        await seConnecter(page, compte);
        await simulerLApi(page);
        await page.goto('/nouveautes');
        await expect(page.getByText(nouveautes.notes[0]!.titre)).toBeVisible();
        const ecran = `nouveautés (${compte}) à ${largeur} px`;
        await verifierAucunDebordement(page, ecran);
        await verifierAucunRecouvrementGeneral(page, ecran);
        await verifierAucunTexteRecouvert(page, ecran);
        await verifierLesCibles(page, ecran);
        await deployerLesMenus(page);
        await verifierAucunDebordement(page, `${ecran}, menus déployés`);
      }
    });
  }
});
