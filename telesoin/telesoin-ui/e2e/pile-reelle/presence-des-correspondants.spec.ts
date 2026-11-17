import { expect, test } from '@playwright/test';

/**
 * Présence des correspondants, sur la pile réelle.
 *
 * <p>Reprend un sondage laissé dans la suite simulée — il s'y trouvait par accident : il
 * interrogeait le vrai serveur depuis des scénarios censés être hermétiques, et faisait donc
 * dépendre de Docker deux cent soixante essais qui n'en ont pas besoin. Il s'authentifiait de
 * surcroît par en-têtes, ce que le serveur ne fait plus.
 *
 * <p>Ce qu'il éprouve mérite pourtant d'exister : la liste des correspondants, et le fait qu'un
 * usager qui ferme son onglet en disparaisse. Sans cela, on appelle quelqu'un qui n'est plus là.
 */

const BASE = 'http://localhost:4200';
const USAGERE = '11111111-1111-4111-8111-111111111111';
const MOT_DE_PASSE = 'Telesoin2026!';

test('la liste des correspondants suit qui est réellement connecté', async ({ browser }) => {
  const contexteUsagere = await browser.newContext();
  const pageUsagere = await contexteUsagere.newPage();
  await connecter(pageUsagere, 'louise.tremblay');
  await pageUsagere.goto(`${BASE}/mon-espace/${USAGERE}`);
  await pageUsagere.waitForTimeout(2500);

  const contexteInfirmiere = await browser.newContext();
  const pageInfirmiere = await contexteInfirmiere.newPage();
  await connecter(pageInfirmiere, 'inf.tremblay');
  await pageInfirmiere.goto(`${BASE}/usagers/${USAGERE}`);
  await pageInfirmiere.waitForTimeout(2500);

  const pendant = await correspondants(pageInfirmiere);
  expect(pendant.statut).toBe(200);
  expect(pendant.corps.map((c) => c.identifiant)).toContain(USAGERE);
  expect(pendant.corps.find((c) => c.identifiant === USAGERE)?.enLigne,
    'l’usagère est en ligne pendant que son espace est ouvert').toBe(true);

  await contexteUsagere.close();
  await pageInfirmiere.waitForTimeout(3000);

  // Elle a fermé son onglet : la proposer encore ferait appeler quelqu'un qui n'est plus là.
  const apres = await correspondants(pageInfirmiere);
  expect(apres.corps.find((c) => c.identifiant === USAGERE)?.enLigne).toBe(false);

  await contexteInfirmiere.close();
});

/** Ouvre une session par mot de passe : les en-têtes n'authentifient plus rien. */
async function connecter(page: import('@playwright/test').Page, identifiant: string): Promise<void> {
  await page.goto(`${BASE}/connexion`);
  await page.getByLabel('Identifiant').fill(identifiant);
  await page.locator('input[type="password"]').fill(MOT_DE_PASSE);
  await page.getByRole('button', { name: 'Se connecter' }).click();
  await expect(page).not.toHaveURL(/\/connexion/);
}

interface Correspondant {
  readonly identifiant: string;
  readonly enLigne: boolean;
}

async function correspondants(
  page: import('@playwright/test').Page,
): Promise<{ statut: number; corps: Correspondant[] }> {
  return page.evaluate(async (usager) => {
    // Depuis la page : le témoin de session voyage avec la requête, et rien d'autre n'est requis.
    const reponse = await fetch(`/api/appels/usagers/${usager}/correspondants`);
    return { statut: reponse.status, corps: (await reponse.json()) as Correspondant[] };
  }, USAGERE);
}
