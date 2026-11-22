import { expect, test } from '@playwright/test';

import { BASE, seConnecter } from './connexion-reelle';

/**
 * Ouverture d'une tâche et création d'un questionnaire, sur la pile en conteneurs.
 *
 * <p>Les scénarios sur interface simulée éprouvent ce que l'écran envoie ; celui-ci éprouve ce que
 * le serveur en fait. C'est la seule façon de constater qu'une demande construite par l'interface
 * est effectivement acceptée — les deux défauts corrigés ici étaient précisément des demandes
 * rejetées : « 400 » faute d'identifiant lisible, « 422 » faute de code conforme.
 */


test('une tâche s’ouvre pour un usager choisi dans la cohorte', async ({ page }) => {
  const refus: string[] = [];
  page.on('response', (reponse) => {
    if (reponse.url().includes('/api/taches') && reponse.status() >= 400) {
      refus.push(`${reponse.status()} ${reponse.request().method()}`);
    }
  });

  await seConnecter(page, 'intervenante');
  await page.goto(`${BASE}/taches`);
  await page.getByRole('button', { name: 'Ouvrir une tâche', exact: true }).click();

  await page.getByLabel('Usager').fill('1111');
  await page.getByRole('list', { name: 'Usagers trouvés' }).getByRole('button').first().click();
  await page.getByLabel("Ce qu'il y a à faire").fill('Rappeler pour la tension');
  await page.getByLabel('Échéance').fill('2026-12-01');
  await page.getByRole('button', { name: 'Ouvrir la tâche' }).click();

  // Le formulaire se referme à l'enregistrement réussi : c'est le signal que le serveur a accepté.
  await expect(page.getByRole('region', { name: "Ouverture d'une tâche" })).toHaveCount(0, {
    timeout: 15_000,
  });
  expect(refus).toEqual([]);
});

test('un questionnaire se crée avec un code normalisé', async ({ page }) => {
  const refus: string[] = [];
  page.on('response', (reponse) => {
    if (reponse.url().endsWith('/api/questionnaires') && reponse.status() >= 400) {
      refus.push(`${reponse.status()} ${reponse.request().method()}`);
    }
  });

  await seConnecter(page, 'pilote');
  await page.goto(`${BASE}/questionnaires`);
  await page.getByRole('button', { name: /Nouveau questionnaire/ }).click();

  // Un code différent à chaque exécution : le serveur refuse à juste titre un code déjà pris, et
  // ce scénario éprouve la création, non la collision.
  const code = `essai ${Date.now().toString(36)}`;
  await page.getByRole('region', { name: "Création d'un questionnaire" }).getByLabel('Code').fill(code);
  await page.getByLabel('Titre').fill('Questionnaire d’essai');
  await page.getByRole('button', { name: 'Créer le brouillon' }).click();

  await expect(page.getByRole('region', { name: "Création d'un questionnaire" })).toHaveCount(0, {
    timeout: 15_000,
  });
  expect(refus).toEqual([]);
});
