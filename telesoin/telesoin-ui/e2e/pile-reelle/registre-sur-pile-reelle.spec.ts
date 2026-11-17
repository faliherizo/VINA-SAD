import { expect, test } from '@playwright/test';

import { BASE, seConnecter } from './connexion-reelle';

/**
 * Registre des usagers, contre le vrai serveur.
 *
 * <p>L'écran est nouveau, l'API ne l'est pas : ce qui reste à éprouver est la jonction — les noms
 * de champs, la forme de la pagination, le libellé de la source du dossier clinique. Une interface
 * simulée rend ce que sa fixture contient, et validerait un écran que le serveur ne peut pas
 * alimenter.
 *
 * <p>Volontairement sans écriture : créer des fiches à chaque exécution encombrerait le registre de
 * démonstration. La création, le rapatriement et l'import sont éprouvés côté serveur, par
 * {@code RegistreUsagersHttpTest}.
 */



test("l'agent d'inscription lit le registre et compare une identité du dossier clinique", async ({
  page,
}) => {
  const refus: string[] = [];
  page.on('response', (reponse) => {
    // La sonde de session écartée : avant la connexion elle répond « 401 » faute de session, ce
    // qui est le cas normal d'un visiteur et non un refus d'habilitation.
    const estLaSondeDeSession = reponse.url().endsWith('/api/session')
      && reponse.request().method() === 'GET';

    if (reponse.url().includes('/api/') && !estLaSondeDeSession
        && [401, 403].includes(reponse.status())) {
      refus.push(`${reponse.status()} ${new URL(reponse.url()).pathname}`);
    }
  });

  await seConnecter(page, 'inscription');
  await page.goto(`${BASE}/registre-usagers`);

  // Le registre répond, et la pagination du serveur alimente bien le compteur de l'en-tête.
  await expect(page.getByRole('table', { name: /Fiches du registre/ })).toBeVisible();
  const fiches = page.getByRole('table', { name: /Fiches du registre/ }).getByRole('row');
  // Le tableau s'affiche avant ses lignes : compter sans attendre la première fiche mesurait la
  // vitesse du serveur, non le registre.
  await expect(fiches.nth(1)).toBeVisible();
  expect(await fiches.count()).toBeGreaterThan(1);

  await page.getByRole('tab', { name: 'Dossier clinique' }).click();
  await page.getByRole('button', { name: 'Chercher' }).click();

  // La source est nommée par le serveur : rapatrier une identité fictive dans un suivi réel est
  // une erreur difficile à défaire, et l'écran ne doit pas inventer ce libellé.
  await expect(page.getByText(/Source :/)).toBeVisible();

  const premiere = page.locator('.identite').first();
  await expect(premiere).toBeVisible();
  await premiere.getByRole('button', { name: /Comparer|Examiner/ }).click();

  // Quelle que soit l'issue, elle est nommée : « nouveau », « identique » ou « écarts à arbitrer ».
  await expect(
    page.getByRole('heading', { name: /encore inconnue|Aucun écart|Écarts à arbitrer/ }),
  ).toBeVisible();

  await expect(page.getByRole('button', { name: /Rapatrier/ })).toBeVisible();
  expect(refus, 'aucun refus sur un écran ouvert à l’inscription').toEqual([]);
});

test("l'import annonce le format que le serveur applique réellement", async ({ page }) => {
  await seConnecter(page, 'inscription');
  await page.goto(`${BASE}/registre-usagers`);
  await page.getByRole('tab', { name: 'Fichier' }).click();

  // Les colonnes viennent du domaine, non d'une liste recopiée dans l'écran : une colonne ajoutée
  // au serveur apparaîtrait ici sans qu'on y touche, et surtout, aucune colonne annoncée ici ne
  // peut être inconnue du lecteur de fichier.
  for (const colonne of ['nam', 'nom', 'prenom', 'dateDeNaissance']) {
    await expect(page.getByText(colonne, { exact: true })).toBeVisible();
  }
});
