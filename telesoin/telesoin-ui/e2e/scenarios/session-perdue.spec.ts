import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/session-perdue.json' with { type: 'json' };
import { verifierAucunDebordement, verifierAucunRecouvrementGeneral, verifierLesCibles, LARGEURS } from '../librairie/mise-en-page';
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';

/**
 * Bogue des messages d'erreur à l'ouverture et à chaque page : une session perdue côté serveur conduit une fois à la
 * connexion, avec son motif, sans aucun message d'erreur. Cas : `session-perdue.cas.md`.
 */

async function perdreLaSession(page: Page): Promise<void> {
  // Les adresses publiques de la connexion (offres de fédération…) restent servies, comme par le vrai serveur : seule
  // la session, et tout ce qu'elle porte, est refusée.
  await page.route('**/api/**', (route) => {
    const chemin = new URL(route.request().url()).pathname;
    if (chemin.startsWith('/api/session/')) return route.fallback();
    return route.fulfill({ status: DONNEES.refus.statut, contentType: 'application/problem+json', json: DONNEES.refus.corps });
  });
}

async function verifierLeRetourALaConnexion(page: Page, etat: string): Promise<void> {
  await expect(page).toHaveURL(/\/connexion/);
  await expect(page.getByText(DONNEES.messageAttendu)).toHaveCount(1);
  // Les requêtes en vol finissent après la redirection : on laisse passer le temps où les messages paraissaient.
  await page.waitForTimeout(1_500);
  await expect(page.getByText(DONNEES.messageInterdit)).toHaveCount(0);
  await verifierLAccessibilite(page, etat);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${etat} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${etat} — ${nom}`);
    await verifierLesCibles(page, `${etat} — ${nom}`, 24);
  }
}

test.describe('Session perdue côté serveur (bogue des messages d’erreur)', () => {
  test('CE-SP-01 — à l’ouverture : la connexion, son motif, aucun message d’erreur', async ({ page }) => {
    await seConnecter(page, DONNEES.compte as NomDeCompte);
    await simulerLApi(page);
    await perdreLaSession(page);
    await page.goto(DONNEES.ecranDeDepart);
    await verifierLeRetourALaConnexion(page, 'Session perdue — ouverture');
  });

  test('CE-SP-02 — en changeant de page : la connexion, son motif, aucun message d’erreur', async ({ page }) => {
    await seConnecter(page, DONNEES.compte as NomDeCompte);
    await simulerLApi(page);
    await page.goto(DONNEES.ecranDeDepart);
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();

    await perdreLaSession(page);
    // Navigation interne à l'application, comme un clic dans le menu : l'onglet n'est pas rechargé.
    await page.evaluate((destination) => {
      history.pushState({}, '', destination);
      dispatchEvent(new PopStateEvent('popstate'));
    }, DONNEES.destination);
    await verifierLeRetourALaConnexion(page, 'Session perdue — navigation');
  });
});
