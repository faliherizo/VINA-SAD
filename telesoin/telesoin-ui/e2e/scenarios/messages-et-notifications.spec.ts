import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/messages-et-notifications.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * US-580 (ADR-0181, note 13; maquette E16) : une seule page « Messages », ouverte par l'entrée de la barre, qui réunit
 * les échanges entre intervenants, la messagerie avec l'usager et les avis — chacun à son adresse, chacun avec son
 * nombre de non-lus ou d'avis écrit dans son nom accessible. Cas : `messages-et-notifications.cas.md`; données :
 * `donnees/messages-et-notifications.json`. Écrite à la story, lancée à la passe finale.
 */

async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  while ((await fermer.count()) > 0) {
    await fermer.first().click({ timeout: 2_000 }).catch(() => undefined);
  }
}

async function verifierLEtat(page: Page, etat: string): Promise<void> {
  await fermerLesMessages(page);
  await verifierLAccessibilite(page, etat);
  const { width, height } = page.viewportSize() ?? { width: 1280, height: 800 };
  for (const { nom, largeur, hauteur } of DONNEES.largeurs) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${etat} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${etat} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${etat} — ${nom}`);
    await verifierLesCibles(page, `${etat} — ${nom}`, 44);
  }
  await page.setViewportSize({ width, height });
}

/** Les lectures des avis et des échanges, enregistrées après la doublure commune : elles l'emportent sur elle. */
async function simulerLesMessages(page: Page): Promise<void> {
  await page.route('**/api/echanges', (route) => route.fulfill({ json: DONNEES.echanges }));
  await page.route('**/api/echanges/appels/entrants', (route) => route.fulfill({ json: [] }));
  await page.route('**/api/taches/compteurs', (route) => route.fulfill({ json: DONNEES.compteursDesTaches }));
  await page.route('**/api/planification/mes-avis-d-affectation', (route) => route.fulfill({ json: DONNEES.affectations }));
  await page.route('**/api/planification/mes-avis-d-affectation/*/prise-de-connaissance', (route) =>
    route.fulfill({ json: { ...DONNEES.affectations[0], prisEnConnaissance: true } }));
  await page.route('**/api/interfaces/changements-de-situation?**', (route) => route.fulfill({ json: DONNEES.changements }));
}

async function ouvrir(page: Page, compte: NomDeCompte, chemin: string): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await simulerLesMessages(page);
  await page.goto(chemin);
}

const entreeDeLaBarre = (page: Page) => page.getByRole('link', { name: /^Messages :/ });
const vues = (page: Page) => page.getByRole('navigation', { name: DONNEES.navigation, exact: true });

test.describe('Messages et notifications réunis (E16)', () => {
  test('CE-580-01 et 02 — l’entrée de la barre réunit les non-lus et mène à la vue où ils attendent', async ({ page }) => {
    await ouvrir(page, 'intervenant', '/tableau-bord');
    await expect(entreeDeLaBarre(page)).toHaveAccessibleName(DONNEES.barre.intervenant);
    await expect(entreeDeLaBarre(page)).toContainText('5');

    await entreeDeLaBarre(page).click();
    await expect(page).toHaveURL(/\/echanges$/);
    await expect(vues(page).getByRole('link')).toHaveCount(3);
    for (const [rang, lien] of DONNEES.liens.entries()) {
      await expect(vues(page).getByRole('link').nth(rang)).toContainText(lien);
    }
    await expect(vues(page).getByRole('link').nth(0)).toHaveAccessibleName(/3 non lu\(s\)/);
    await expect(vues(page).getByRole('link').nth(1)).toHaveAccessibleName(/2 non lu\(s\)/);
    await expect(vues(page).getByRole('link').nth(2)).toHaveAccessibleName(/2 à traiter/);
    await expect(vues(page).getByRole('link', { name: new RegExp(`^${DONNEES.liens[0]}`) })).toHaveAttribute('aria-current', 'page');
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(DONNEES.titres.echanges);
    await expect(page.getByRole('navigation', { name: 'Navigation principale' }).locator('[aria-current="page"]')).toHaveCount(0);
    await expect(entreeDeLaBarre(page)).toHaveClass(/acces--actif/);
    await verifierLEtat(page, 'E16 — échanges');
  });

  test('CE-580-03 à 05 — les avis réunis, chacun un article titré, pris en connaissance sans perdre le focus', async ({ page }) => {
    await ouvrir(page, 'intervenant', '/echanges');
    await vues(page).getByRole('link', { name: new RegExp(`^${DONNEES.liens[2]}`) }).click();
    await expect(page).toHaveURL(/\/messages$/);
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(DONNEES.titres.avis);
    await expect(page.getByText(DONNEES.rappel)).toBeVisible();
    await expect(page.getByRole('status').filter({ hasText: DONNEES.avis.resumeIntervenant })).toHaveCount(1);
    await expect(page.getByRole('article', { name: 'Affectation changée' })).toContainText('Action requise');
    await expect(page.getByRole('article', { name: 'Tâches en retard' })).toBeVisible();
    await verifierLEtat(page, 'E16 — avis');

    await page.getByRole('button', { name: DONNEES.avis.prendreConnaissance }).click();
    await expect(page.getByRole('article', { name: 'Affectation changée' })).toHaveCount(0);
    await expect(page.getByRole('status').filter({ hasText: DONNEES.avis.prisEnConnaissance })).toHaveCount(1);
    await expect(page.getByRole('heading', { name: DONNEES.avis.liste, exact: true })).toBeFocused();
    await verifierLEtat(page, 'E16 — avis pris en connaissance');

    await page.getByRole('link', { name: DONNEES.avis.ouvrirLesTaches }).click();
    await expect(page).toHaveURL(/\/taches/);
  });

  test('CE-580-06 — le pilote tranche un changement de situation depuis ses avis', async ({ page }) => {
    await ouvrir(page, 'pilote', '/messages');
    await page.getByRole('link', { name: DONNEES.avis.trancher }).click();
    await expect(page).toHaveURL(/\/changements-de-situation/);
  });

  test('CE-580-07 — l’usager n’a qu’une vue : la messagerie, sans navigation', async ({ page }) => {
    await ouvrir(page, 'usager', '/mon-suivi');
    await entreeDeLaBarre(page).click();
    await expect(page).toHaveURL(/\/messagerie$/);
    await expect(vues(page)).toHaveCount(0);
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(DONNEES.titres.messagerie);
    await verifierLEtat(page, 'E16 — messagerie de l’usager');

    await page.goto('/messages');
    await expect(page).toHaveURL(/\/messagerie$/);
  });

  test('CE-580-08 — le lien « Échanges » du portail partenaire mène toujours à /echanges', async ({ page }) => {
    await ouvrir(page, 'partenaire', '/portail-partenaire');
    await page.getByRole('navigation', { name: 'Sections du portail', exact: true })
      .getByRole('link', { name: DONNEES.portail.echanges, exact: true }).click();
    await expect(page).toHaveURL(/\/echanges$/);
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(DONNEES.titres.echanges);
  });
});
