import { expect, test } from '@playwright/test';

import { BASE, ouvrirUneSessionApi, seConnecter } from './connexion-reelle';

/**
 * Le formulaire d'entrée en parc ne propose que des modèles que la plateforme décode.
 *
 * <p>Sur la pile réelle, parce que c'est le serveur qui tient le catalogue : une interface simulée
 * rendrait sa fixture, et validerait une liste que le vrai décodeur ignore.
 *
 * <p>Chaque code offert ici est un code que l'appairage acceptera — c'est la même liste, tenue au
 * même endroit. Ce que VINA Banc d'objets connectés éprouve en plus, et qu'aucun essai
 * d'interface ne peut établir : que la trame réelle de chacun de ces modèles est effectivement
 * décodée (objets-connectes-catalogue.spec.ts; le banc sort en erreur au premier refus).
 */


test('les modèles offerts sont ceux du catalogue du serveur', async ({ page }) => {
  await seConnecter(page, 'magasinier');

  await page.goto(`${BASE}/parc`);
  await page.getByRole('button', { name: 'Entrer un appareil' }).click();

  // Le catalogue arrive du serveur après l'ouverture du formulaire : lire les options avant lui
  // rendrait une liste vide, et l'essai échouerait sur sa propre hâte.
  const modele = page.getByLabel('Modèle', { exact: true });
  await expect(modele.locator('option:not([value=""]):not([value="hors-catalogue"])').first()).toBeAttached();

  const codesOfferts = await modele
    .locator('option')
    .evaluateAll((options) =>
      options.map((option) => (option as HTMLOptionElement).value).filter((valeur) =>
        valeur !== '' && valeur !== 'hors-catalogue',
      ),
    );

  // Interrogé avec un témoin de session : les en-têtes n'authentifient plus rien hors
  // développement, et c'est bien ce que cet essai doit éprouver — la chaîne complète.
  const catalogue = (await (
    await fetch(`${BASE}/api/objets-connectes/modeles`, {
      headers: { Cookie: (await ouvrirUneSessionApi('magasinier')).cookie },
    })
  ).json()) as Array<{ code: string }>;

  expect(codesOfferts.length).toBeGreaterThan(0);
  expect([...codesOfferts].sort()).toEqual(catalogue.map((modele) => modele.code).sort());
});

test('le modèle choisi impose sa famille, telle que le serveur la déclare', async ({ page }) => {
  await seConnecter(page, 'magasinier');

  await page.goto(`${BASE}/parc`);
  await page.getByRole('button', { name: 'Entrer un appareil' }).click();

  // Le glucomètre transmet sa concentration en mol/L : c'est le piège de ce profil, et le
  // simulateur l'emprunte volontairement. Encore faut-il que l'appareil soit entré en parc sous le
  // bon code, sans quoi le décodeur ne saura pas quel format appliquer.
  await page.getByLabel('Modèle', { exact: true }).selectOption('BLE-GLUCOMETRE-GENERIQUE');
  await expect(page.getByLabel('Famille', { exact: true })).toHaveValue('GLUCOMETRE');
  await expect(page.getByText(/Bluetooth Low Energy/)).toBeVisible();
});
