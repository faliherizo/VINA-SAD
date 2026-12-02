import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { DONNEES, simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

/**
 * Formulaires de création : tâche et questionnaire.
 *
 * <p>Ces deux écrans partageaient le même défaut, sous deux formes. Ils demandaient une valeur que
 * l'utilisateur ne pouvait pas produire de tête — un identifiant de trente-six caractères pour la
 * tâche, un code respectant une convention non écrite pour le questionnaire — puis renvoyaient
 * l'erreur du serveur : « 400 » sans explication dans un cas, « ne convient pas » dans l'autre.
 *
 * <p>Ce que ces scénarios fixent : <strong>une demande invalide ne doit pas pouvoir partir</strong>.
 * On choisit dans une liste plutôt que de taper, et ce qu'on tape est normalisé sous les yeux.
 */

const USAGER = '11111111-1111-4111-8111-111111111111';

/**
 * Le champ « Usager » du formulaire, désigné par son rôle : depuis la refonte (US-568), la barre supérieure porte
 * aussi une recherche d'usager, que le seul libellé ne distingue pas.
 */
const champUsager = (page: Page) => page.getByRole('searchbox', { name: /^Usager/ });

test.describe('Ouvrir une tâche', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/taches');
    await page.getByRole('button', { name: 'Ouvrir une tâche', exact: true }).click();
  });

  test('ne demande plus de taper un identifiant', async ({ page }) => {
    const formulaire = page.getByRole('region', { name: "Ouverture d'une tâche" });

    // Personne ne saisit trente-six caractères sans faute : la valeur tapée n'était même pas
    // lisible par le serveur, qui répondait « 400 » sans rien dire d'utile.
    await expect(formulaire.getByText(/Cherchez parmi les usagers que vous suivez/)).toBeVisible();
  });

  test('empêche d’ouvrir une tâche tant qu’aucun usager n’est choisi', async ({ page }) => {
    await page.getByLabel("Ce qu'il y a à faire").fill('Rappeler pour la tension');

    // Le bouton inactif est ce qui rend la requête invalide impossible, plutôt que refusée.
    await expect(page.getByRole('button', { name: 'Ouvrir la tâche' })).toBeDisabled();
  });

  test('trouve un usager de la cohorte et le retient', async ({ page }) => {
    await champUsager(page).fill('11111111');

    const resultats = page.getByRole('list', { name: 'Usagers trouvés' });
    await expect(resultats).toBeVisible();

    // Deux identifiants voisins ne se distinguent pas à l'œil : la ligne porte aussi le protocole
    // et l'ancienneté du suivi.
    await expect(resultats.getByText(/MPOC/).first()).toBeVisible();
    await expect(resultats.getByText(/jour\(s\)/).first()).toBeVisible();

    await resultats.getByRole('button').first().click();
    await expect(page.getByRole('button', { name: 'Changer', exact: true })).toBeVisible();
  });

  test('ouvre la tâche avec l’identifiant exact de l’usager choisi', async ({ page }) => {
    const envois: string[] = [];
    page.on('request', (requete) => {
      if (requete.method() === 'POST' && requete.url().includes('/api/taches')) {
        envois.push(requete.postData() ?? '');
      }
    });

    await champUsager(page).fill('11111111');
    await page.getByRole('list', { name: 'Usagers trouvés' }).getByRole('button').first().click();
    await page.getByLabel("Ce qu'il y a à faire").fill('Rappeler pour la tension');
    await page.getByLabel('Échéance').fill('2026-09-01');

    await page.getByRole('button', { name: 'Ouvrir la tâche' }).click();

    await expect.poll(() => envois.length).toBeGreaterThan(0);
    expect(JSON.parse(envois[0])).toMatchObject({
      usager: USAGER,
      libelle: 'Rappeler pour la tension',
    });
  });

  test('permet de revenir sur le choix', async ({ page }) => {
    await champUsager(page).fill('11111111');
    await page.getByRole('list', { name: 'Usagers trouvés' }).getByRole('button').first().click();

    await page.getByRole('button', { name: 'Changer', exact: true }).click();

    await expect(champUsager(page)).toBeVisible();
    await expect(page.getByRole('button', { name: 'Ouvrir la tâche' })).toBeDisabled();
  });

  test('le dit quand la recherche ne trouve rien', async ({ page }) => {
    await simulerLApi(page, { cohorte: { elements: [], numeroPage: 0, taillePage: 10, total: 0 } });
    await page.reload();
    await page.getByRole('button', { name: 'Ouvrir une tâche', exact: true }).click();
    await champUsager(page).fill('zzz');

    await expect(page.getByText(/Aucun usager suivi ne correspond/)).toBeVisible();
  });

  test('offre des cibles confortables sur les résultats', async ({ page }) => {
    await champUsager(page).fill('11111111');
    const boite = await page
      .getByRole('list', { name: 'Usagers trouvés' })
      .getByRole('button')
      .first()
      .boundingBox();

    expect(boite?.height ?? 0).toBeGreaterThanOrEqual(44);
  });

  test("respecte l'accessibilité WCAG 2.1 AA", async ({ page }) => {
    await champUsager(page).fill('11111111');
    await expect(page.getByRole('list', { name: 'Usagers trouvés' })).toBeVisible();

    await verifierLAccessibilite(page, 'Ouverture d’une tâche');
  });
});

// La page porte aussi le formulaire des gabarits de notes (lot D4) : le champ « Code » visé est celui de la création.
test.describe('Créer un questionnaire', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/questionnaires');
    await page.getByRole('button', { name: /Nouveau questionnaire/ }).click();
  });

  test('normalise le code pendant la frappe', async ({ page }) => {
    const champ = page.getByRole('region', { name: "Création d'un questionnaire" }).getByLabel('Code');
    await champ.fill('cat mpoc évalué');

    // Le pilote écrivait « cat mpoc », lisait « ne convient pas », et devait deviner la règle.
    await expect(champ).toHaveValue('CAT-MPOC-EVALUE');
  });

  test('refuse d’envoyer un code déjà pris, et le dit avant l’envoi', async ({ page }) => {
    const existant = DONNEES.questionnaires.elements[0].code;
    await page.getByRole('region', { name: "Création d'un questionnaire" }).getByLabel('Code').fill(existant);

    await expect(page.getByText(/déjà pris par un brouillon existant/)).toBeVisible();
    await expect(page.getByRole('button', { name: 'Créer le brouillon' })).toBeDisabled();
  });

  test('n’envoie rien tant que le code est vide', async ({ page }) => {
    await expect(page.getByRole('button', { name: 'Créer le brouillon' })).toBeDisabled();
  });

  test('crée le brouillon avec le code normalisé', async ({ page }) => {
    const envois: string[] = [];
    page.on('request', (requete) => {
      if (requete.method() === 'POST' && requete.url().endsWith('/api/questionnaires')) {
        envois.push(requete.postData() ?? '');
      }
    });

    await page.getByRole('region', { name: "Création d'un questionnaire" }).getByLabel('Code').fill('suivi douleur');
    await page.getByLabel('Titre').fill('Suivi de la douleur');
    await page.getByRole('button', { name: 'Créer le brouillon' }).click();

    await expect.poll(() => envois.length).toBeGreaterThan(0);
    expect(JSON.parse(envois[0])).toMatchObject({ code: 'SUIVI-DOULEUR' });
  });

  test("respecte l'accessibilité WCAG 2.1 AA, code en collision", async ({ page }) => {
    await page.getByRole('region', { name: "Création d'un questionnaire" }).getByLabel('Code').fill(DONNEES.questionnaires.elements[0].code);
    await expect(page.getByText(/déjà pris/)).toBeVisible();

    await verifierLAccessibilite(page, 'Création d’un questionnaire');
  });
});
