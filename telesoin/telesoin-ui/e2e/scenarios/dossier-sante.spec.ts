import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

const USAGER = '11111111-1111-4111-8111-111111111111';

/**
 * Dossier de santé et aide à l'interprétation.
 *
 * <p>Ce que ces scénarios protègent n'est pas l'aspect de l'écran, mais quatre décisions cliniques
 * qui se perdent au premier remaniement :
 *
 * <ul>
 *   <li>une criticité d'allergie n'est <strong>jamais portée par la seule couleur</strong> ;</li>
 *   <li>le volet allergique <strong>dit son état</strong> — « non documentées » n'est pas une liste
 *       vide ;</li>
 *   <li>une lecture automatique <strong>annonce qu'elle n'a pas été relue</strong> avant d'exposer
 *       son contenu, et ne propose alors aucune tâche ;</li>
 *   <li>le pilotage clinique <strong>lit sans écrire</strong>.</li>
 * </ul>
 */

test.describe('Dossier de santé', () => {
  test('sert les cinq volets, la criticité toujours écrite en toutes lettres', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);

    // Le bandeau d'alerte remonte les allergies graves avant tout le reste : c'est l'information
    // dont l'omission coûte le plus cher.
    await expect(page.getByText('Pénicilline — Potentiellement fatale')).toBeVisible();

    await expect(page.getByRole('tab', { name: /Problèmes/ })).toBeVisible();
    await expect(page.getByText('Maladie pulmonaire obstructive chronique')).toBeVisible();
    await expect(page.getByText('CIM-10 J44')).toBeVisible();

    await page.getByRole('tab', { name: /Allergies/ }).click();
    // Le libellé, non la seule pastille : c'est le critère 1.4.1 de la WCAG.
    await expect(page.getByText('Potentiellement fatale').first()).toBeVisible();
    await expect(page.getByText('Œdème de Quincke en 2019.')).toBeVisible();

    await page.getByRole('tab', { name: /Médication/ }).click();
    // Aussi lu à la carte de la médication en SAD (ADR-0176) : le premier est celui du volet.
    await expect(page.getByText('Tiotropium 18 µg, inhalateur').first()).toBeVisible();
    // Un traitement arrêté conserve son motif : « pourquoi a-t-elle cessé son bêtabloquant ? »
    // est la question qui suit toute décompensation.
    await expect(page.getByText('Bradycardie symptomatique à 44/min.')).toBeVisible();

    await page.getByRole('tab', { name: /Consultations/ }).click();
    await expect(page.getByText('Exacerbation légère ; expectorations claires, apyrétique.')).toBeVisible();
    // Le contexte figé à la clôture : ce qui était su au moment de la décision.
    await expect(page.getByText(/Ce qui était su au moment de la décision/)).toBeVisible();
    await expect(page.getByText(/Pénicilline — potentiellement fatale/)).toBeVisible();
  });

  test('distingue une consultation close d’une consultation en cours', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);
    await page.getByRole('tab', { name: /Consultations/ }).click();

    await expect(page.getByText('En cours')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Conclure' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Rectifier' })).toBeVisible();
  });

  test('la température exige sa voie de mesure, et l’écran le dit avant la saisie', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);
    await page.getByRole('tab', { name: /Consultations/ }).click();
    await page.getByRole('button', { name: 'Consigner une consultation' }).click();

    await expect(
      page.getByText(/38,2 axillaire et rectal ne décrivent pas le même état/),
    ).toBeVisible();
    await expect(page.getByLabel('Voie de mesure')).toBeVisible();
    // FONC-T03 : types et voies viennent des référentiels de l'établissement; « — » reste offert.
    await expect(page.getByLabel('Voie de mesure').locator('option')).toHaveText(['—', 'Buccale', 'Axillaire', 'Rectale']);
    await expect(page.getByLabel('Type de consultation').locator('option:checked')).toHaveText('Téléconsultation');
  });

  test('catégories, criticités et sources viennent des référentiels, leurs attributs dictent les champs', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);

    // FONC-T03 : la criticité « exige la réaction » par son attribut, non par son code.
    await page.getByRole('tab', { name: /Allergies/ }).click();
    await page.getByRole('button', { name: 'Consigner une allergie' }).click();
    await expect(page.getByLabel('Catégorie').locator('option')).toHaveText(['Médicament', 'Aliment', 'Environnement']);
    await expect(page.getByLabel('Catégorie')).toHaveAccessibleDescription(/catégorie médicamenteuse/);
    await expect(page.getByLabel('Criticité').locator('option')).toHaveText(['Légère', 'Modérée', 'Sévère', 'Potentiellement fatale']);
    await expect(page.getByLabel('Réaction observée')).not.toHaveAttribute('required', '');
    await page.getByLabel('Criticité').selectOption({ label: 'Potentiellement fatale' });
    await expect(page.getByLabel('Réaction observée')).toHaveAttribute('required', '');
    await expect(page.getByText(/Obligatoire pour cette criticité/)).toBeVisible();
    await verifierLAccessibilite(page);

    // La source « exige un prescripteur » par son attribut : le champ n'apparaît qu'alors.
    await page.getByRole('tab', { name: /Médication/ }).click();
    await page.getByRole('button', { name: 'Consigner un médicament' }).click();
    await expect(page.getByLabel("Source de l'information").locator('option')).toHaveText(
      ['Prescription', 'Déclaré par la personne', 'Relevé de pharmacie'],
    );
    await expect(page.getByLabel('Prescripteur')).toBeVisible();
    await page.getByLabel("Source de l'information").selectOption({ label: 'Déclaré par la personne' });
    await expect(page.getByLabel('Prescripteur')).toHaveCount(0);
    await verifierLAccessibilite(page);
  });

  test('la chronologie ordonne sur la survenue et signale les saisies différées', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);
    await page.getByRole('tab', { name: /Chronologie/ }).click();

    const entrees = page.locator('.entree');
    await expect(entrees.first()).toContainText("Appel de suivi");
    // La mesure prise le 15 et reçue le 17 porte les deux dates : c'est ce qui distingue
    // « l'événement a eu lieu le 15 » de « on l'a su le 17 ».
    await expect(page.getByText(/consigné le/).first()).toBeVisible();

    await page.getByRole('button', { name: 'Mesures' }).click();
    await expect(page.locator('.entree')).toHaveCount(1);
    await expect(page.locator('.entree')).toContainText('Saturation en oxygène');
  });

  test('le pilotage clinique lit le dossier et n’y écrit rien', async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);

    await expect(page.getByText('Maladie pulmonaire obstructive chronique')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Consigner un problème' })).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'Demander une lecture' })).toHaveCount(0);
  });

  test('les onglets se parcourent entièrement au clavier', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);

    await page.getByRole('tab', { name: /Problèmes/ }).focus();
    await page.keyboard.press('ArrowRight');
    await expect(page.getByRole('tab', { name: /Allergies/ })).toHaveAttribute(
      'aria-selected',
      'true',
    );
    await page.keyboard.press('End');
    await expect(page.getByRole('tab', { name: /Chronologie/ })).toHaveAttribute(
      'aria-selected',
      'true',
    );
  });

  test('respecte l’accessibilité, au repos et formulaire ouvert', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);
    await verifierLAccessibilite(page);

    await page.getByRole('button', { name: 'Consigner un problème' }).click();
    await verifierLAccessibilite(page);

    await page.getByRole('tab', { name: /Médication/ }).click();
    await page.getByRole('button', { name: 'Consigner un médicament' }).click();
    await verifierLAccessibilite(page);
  });

  test('l’autocomplétion des produits est utilisable au clavier et annoncée', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);
    await page.getByRole('tab', { name: /Médication/ }).click();
    await page.getByRole('button', { name: 'Consigner un médicament' }).click();

    const champ = page.getByRole('combobox', { name: 'Médicament' });
    // Deux caractères ne proposent rien : en deçà, la liste est trop longue pour être lue, et on
    // finit par choisir la première ligne — le geste que l'autocomplétion devait éviter.
    await champ.fill('me');
    await expect(page.getByRole('listbox')).toHaveCount(0);

    await champ.fill('met');
    await expect(page.getByRole('listbox', { name: 'Produits proposés' })).toBeVisible();
    await expect(page.getByRole('option', { name: /Metoprolol/ })).toBeVisible();

    await champ.press('ArrowDown');
    await champ.press('Enter');
    await expect(champ).toHaveValue(/Metoprolol/);

    // La liste déroulante ne recouvre rien : elle a poussé le contenu, pas masqué le champ suivant.
    await expect(page.getByLabel('Posologie')).toBeVisible();
    // FONC-T03 : les voies viennent du référentiel de l'établissement, la première retenue d'office.
    const voie = page.getByLabel("Voie d'administration");
    await expect(voie.locator('option')).toHaveText(['Voie orale', 'Voie inhalée', 'Voie sous-cutanée', 'Autre voie']);
    await expect(voie.locator('option:checked')).toHaveText('Voie orale');
    await verifierLAccessibilite(page);
  });
});

test.describe("Aide à l'interprétation", () => {
  test('annonce qu’une lecture n’a pas été relue, et n’ouvre alors aucune tâche', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);

    const panneau = page.getByRole('region', { name: "Aide à l'interprétation" });
    await expect(panneau.getByText('En attente de revue')).toBeVisible();
    await expect(
      panneau.getByText(/ne fonde aucune décision tant qu'une personne soignante ne l'a pas relue/),
    ).toBeVisible();
    // La suite ne se retient pas tant que la lecture n'est pas relue.
    await expect(panneau.getByRole('button', { name: /Retenir et ouvrir une tâche/ })).toHaveCount(0);
  });

  test('présente les pistes avec leurs éléments à vérifier, jamais seules', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);

    await expect(page.getByText(/Pistes proposées — à confirmer par examen clinique/)).toBeVisible();
    await expect(page.getByText("Piste d'exacerbation respiratoire")).toBeVisible();
    await expect(page.getByText('auscultation pulmonaire')).toBeVisible();
  });

  test('affiche toujours la signature du rédacteur et la fenêtre lue', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);

    await expect(page.getByText(/Rédigée par Règles locales VINA TÉLÉSOIN v1/)).toBeVisible();
    await expect(page.getByText(/12 donnée\(s\) lue\(s\)/)).toBeVisible();
  });

  test('dit le consentement et ce que le rédacteur configuré fait des données', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);

    await expect(page.getByText('Consentement accordé')).toBeVisible();
    await expect(page.getByText(/aucune donnée ne sort du parc/)).toBeVisible();
  });

  test('la file des lectures en attente conduit au dossier', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/interpretations');

    await expect(page.getByRole('heading', { name: 'Lectures en attente de revue' })).toBeVisible();
    await expect(page.getByText('À évaluer')).toBeVisible();
    await expect(page.getByRole('link', { name: 'Ouvrir le dossier pour relire' })).toBeVisible();
    await verifierLAccessibilite(page);
  });

  test('le pilotage lit la file sans pouvoir statuer', async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/interpretations');

    await expect(page.getByText('À évaluer')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Valider sans commentaire' })).toHaveCount(0);
  });
});

test.describe('Ma santé — espace de l’usager', () => {
  test('présente les allergies en premier, en lecture seule', async ({ page }) => {
    await seConnecter(page, 'usager');
    await simulerLApi(page);
    await page.goto(`/mon-espace/${USAGER}`);

    const maSante = page.getByRole('region', { name: 'Ma santé' });
    await expect(maSante.getByRole('heading', { name: 'Mes allergies' })).toBeVisible();
    await expect(maSante.getByText('Potentiellement fatale')).toBeVisible();

    // Aucune saisie : le téléphone d'une personne suivie n'est pas le lieu où l'on consigne un
    // diagnostic.
    await expect(maSante.getByRole('button', { name: /Consigner/ })).toHaveCount(0);
  });

  test('offre le rapport de santé relu, et le choix sur l’aide automatisée', async ({ page }) => {
    await seConnecter(page, 'usager');
    await simulerLApi(page);
    await page.goto(`/mon-espace/${USAGER}`);

    await expect(page.getByRole('heading', { name: 'Mon rapport de santé' })).toBeVisible();
    await expect(page.getByText('Relu par inf.tremblay')).toBeVisible();
    // Les pistes cliniques ne sortent jamais vers l'usager.
    await expect(page.getByText("Piste d'exacerbation respiratoire")).toHaveCount(0);

    await expect(
      page.getByRole('heading', { name: "Mon choix sur l'aide automatisée" }),
    ).toBeVisible();
    await expect(
      page.getByLabel(/J'accepte qu'une aide automatisée relise mon dossier/),
    ).toBeVisible();
  });

  test('respecte l’accessibilité', async ({ page }) => {
    await seConnecter(page, 'usager');
    await simulerLApi(page);
    await page.goto(`/mon-espace/${USAGER}`);
    await verifierLAccessibilite(page);
  });
});

test.describe('Organisation du réseau', () => {
  test('présente territoires, points de service et équipes', async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/organisation');

    await expect(page.getByText('Capitale-Nationale Est')).toBeVisible();
    await expect(page.getByText('CLSC de Charlesbourg')).toBeVisible();
    // Deux occurrences : « Mes équipes » et la liste complète. On vise la seconde.
    // « exact » : sans lui, « Équipes » désigne aussi la région « Mes équipes ».
    const toutes = page.getByRole('region', { name: 'Équipes', exact: true });
    await expect(toutes.getByText('Équipe de télésuivi A')).toBeVisible();
    // Une équipe désactivée demeure visible : les épisodes qu'elle a suivis la référencent.
    await expect(toutes.getByText('Équipe de nuit (dissoute)')).toBeVisible();
    await expect(page.getByText('Désactivée')).toBeVisible();
  });

  test('une intervenante consulte l’organisation sans la régler', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/organisation');

    await expect(page.getByRole('heading', { name: 'Mes équipes' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Constituer une équipe' })).toHaveCount(0);
  });

  test('respecte l’accessibilité, formulaire ouvert', async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/organisation');
    await verifierLAccessibilite(page);

    await page.getByRole('button', { name: 'Constituer une équipe' }).click();
    await verifierLAccessibilite(page);
  });
});
