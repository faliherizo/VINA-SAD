import { expect, test } from '@playwright/test';

import { BASE, seConnecter } from './connexion-reelle';

/**
 * La photo de profil se charge une fois, et une seule.
 *
 * <p>Elle se rechargeait sans fin : l'effet qui la demande appelait une libération qui
 * <em>lisait</em> le signal d'adresse, dans le contexte de suivi de l'effet. Celui-ci dépendait
 * donc de ce qu'il écrivait, et se redéclenchait à chaque écriture — une requête après l'autre,
 * tant que l'écran restait ouvert.
 *
 * <p>Le défaut ne se voit pas à l'écran : la photo s'affiche, l'application paraît normale. Il ne
 * se voit qu'en comptant les requêtes — d'où cet essai, qui les compte.
 */
test('la photo de profil n’est pas redemandée en boucle', async ({ page }) => {
  const demandes: string[] = [];
  page.on('request', (requete) => {
    if (/\/api\/profils\/.+\/photo/.test(requete.url())) {
      demandes.push(requete.url());
    }
  });

  await seConnecter(page, 'intervenante');
  await page.goto(`${BASE}/mon-compte`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();

  // Assez long pour qu'une boucle se voie : elle produisait des dizaines de requêtes par seconde.
  await page.waitForTimeout(5000);

  expect(demandes.length, `requêtes de photo émises : ${demandes.length}`).toBeLessThanOrEqual(3);
});
