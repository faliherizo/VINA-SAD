import { Page, expect, test } from '@playwright/test';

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

/**
 * Depuis US-571 (ADR-0181, note 4), les volets ne sont plus des onglets : ils se suivent en sections nommées par
 * leur titre, désignées par des liens d'ancrage. Chaque vérification vise donc la section de son volet — le bandeau
 * de l'usager reprend les allergies et les problèmes actifs, et la chronologie redit les titres.
 */
const volet = (page: Page, titre: string) => page.getByRole('region', { name: titre, exact: true });

test.describe('Dossier de santé', () => {
  test('sert les cinq volets, la criticité toujours écrite en toutes lettres', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);

    // Le bandeau d'alerte remonte les allergies graves avant tout le reste : c'est l'information
    // dont l'omission coûte le plus cher.
    await expect(page.getByText('Pénicilline — Potentiellement fatale', { exact: true })).toBeVisible();

    const problemes = volet(page, 'Problèmes de santé');
    await expect(problemes.getByText('Maladie pulmonaire obstructive chronique')).toBeVisible();
    await expect(problemes.getByText('CIM-10 J44')).toBeVisible();

    const allergies = volet(page, 'Allergies et intolérances');
    // Le libellé, non la seule pastille : c'est le critère 1.4.1 de la WCAG.
    await expect(allergies.getByText('Potentiellement fatale').first()).toBeVisible();
    await expect(allergies.getByText('Œdème de Quincke en 2019.')).toBeVisible();

    const medication = volet(page, 'Profil médicamenteux');
    await expect(medication.getByText('Tiotropium 18 µg, inhalateur').first()).toBeVisible();
    // Un traitement arrêté conserve son motif : « pourquoi a-t-elle cessé son bêtabloquant ? »
    // est la question qui suit toute décompensation.
    await expect(medication.getByText('Bradycardie symptomatique à 44/min.')).toBeVisible();

    const consultations = volet(page, 'Consultations');
    await expect(consultations.getByText('Exacerbation légère ; expectorations claires, apyrétique.')).toBeVisible();
    // Le contexte figé à la clôture : ce qui était su au moment de la décision.
    await expect(consultations.getByText(/Ce qui était su au moment de la décision/)).toBeVisible();
    await expect(consultations.getByText(/Pénicilline — potentiellement fatale/)).toBeVisible();
  });

  test('distingue une consultation close d’une consultation en cours', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);
    const consultations = volet(page, 'Consultations');

    await expect(consultations.getByText('En cours')).toBeVisible();
    // Chaque geste nomme la consultation qu'il touche (WCAG 2.4.6, 2.5.3).
    await expect(consultations.getByRole('button', { name: 'Conclure la consultation « Suivi de l\'exacerbation »', exact: true })).toBeVisible();
    await expect(consultations.getByRole('button', {
      name: 'Rectifier la consultation « Essoufflement croissant depuis trois jours »', exact: true,
    })).toBeVisible();
  });

  test('la température exige sa voie de mesure, et l’écran le dit avant la saisie', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);
    await volet(page, 'Consultations').getByRole('button', { name: 'Consigner une consultation' }).click();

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
    const allergies = volet(page, 'Allergies et intolérances');
    await allergies.getByRole('button', { name: 'Consigner une allergie' }).click();
    await expect(allergies.getByLabel('Catégorie').locator('option')).toHaveText(['Médicament', 'Aliment', 'Environnement']);
    await expect(allergies.getByLabel('Catégorie')).toHaveAccessibleDescription(/catégorie médicamenteuse/);
    await expect(allergies.getByLabel('Criticité').locator('option')).toHaveText(['Légère', 'Modérée', 'Sévère', 'Potentiellement fatale']);
    await expect(allergies.getByLabel('Réaction observée')).not.toHaveAttribute('required', '');
    await allergies.getByLabel('Criticité').selectOption({ label: 'Potentiellement fatale' });
    await expect(allergies.getByLabel('Réaction observée')).toHaveAttribute('required', '');
    await expect(allergies.getByText(/Obligatoire pour cette criticité/)).toBeVisible();
    await verifierLAccessibilite(page);

    // La source « exige un prescripteur » par son attribut : le champ n'apparaît qu'alors.
    const medication = volet(page, 'Profil médicamenteux');
    await medication.getByRole('button', { name: 'Consigner un médicament' }).click();
    await expect(medication.getByLabel("Source de l'information").locator('option')).toHaveText(
      ['Prescription', 'Déclaré par la personne', 'Relevé de pharmacie'],
    );
    await expect(medication.getByLabel('Prescripteur')).toBeVisible();
    await medication.getByLabel("Source de l'information").selectOption({ label: 'Déclaré par la personne' });
    await expect(medication.getByLabel('Prescripteur')).toHaveCount(0);
    await verifierLAccessibilite(page);
  });

  test('la chronologie ordonne sur la survenue et signale les saisies différées', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);
    const chronologie = volet(page, 'Chronologie de santé');

    const entrees = chronologie.locator('.entree');
    await expect(entrees.first()).toContainText("Appel de suivi");
    // La mesure prise le 15 et reçue le 17 porte les deux dates : c'est ce qui distingue
    // « l'événement a eu lieu le 15 » de « on l'a su le 17 ».
    await expect(chronologie.getByText(/consigné le/).first()).toBeVisible();

    await chronologie.getByRole('button', { name: 'Mesures' }).click();
    await expect(entrees).toHaveCount(1);
    await expect(entrees).toContainText('Saturation en oxygène');
  });

  test('le pilotage clinique lit le dossier et n’y écrit rien', async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);

    await expect(volet(page, 'Problèmes de santé').getByText('Maladie pulmonaire obstructive chronique')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Consigner un problème' })).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'Demander une lecture' })).toHaveCount(0);
  });

  test('les volets se joignent entièrement au clavier', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);
    const liens = page.getByRole('navigation', { name: 'Volets du dossier de santé' });

    // Le lien d'ancrage, suivi au clavier, porte le focus sur le titre du volet : la tabulation suivante repart
    // de là, et non du haut de la page.
    await liens.getByRole('link', { name: 'Allergies', exact: true }).press('Enter');
    await expect(page.getByRole('heading', { level: 2, name: 'Allergies et intolérances' })).toBeFocused();
    await liens.getByRole('link', { name: 'Chronologie et mesures', exact: true }).press('Enter');
    await expect(page.getByRole('heading', { level: 2, name: 'Chronologie de santé' })).toBeFocused();
  });

  test('respecte l’accessibilité, au repos et formulaire ouvert', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);
    await expect(volet(page, 'Problèmes de santé')).toBeVisible();
    await verifierLAccessibilite(page);

    await page.getByRole('button', { name: 'Consigner un problème' }).click();
    await verifierLAccessibilite(page);

    await page.getByRole('button', { name: 'Consigner un médicament' }).click();
    await verifierLAccessibilite(page);
  });

  test('les gestes sur une ligne s’ouvrent dans le flux, exigent leur motif et rendent le focus', async ({ page }) => {
    const fenetres: string[] = [];
    page.on('dialog', (fenetre) => {
      fenetres.push(fenetre.message());
      void fenetre.dismiss();
    });
    const envois: string[] = [];
    page.on('request', (requete) => {
      if (requete.method() === 'POST' && /\/sante\/(problemes|medication)\/[^/]+\//.test(requete.url())) {
        envois.push(`${new URL(requete.url()).pathname.replace(/^.*\/sante/, '')} ${requete.postData() ?? ''}`);
      }
    });
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);

    const problemes = volet(page, 'Problèmes de santé');
    const signaler = problemes.getByRole('button', {
      name: 'Signaler une erreur sur « Maladie pulmonaire obstructive chronique »', exact: true,
    });
    await signaler.click();
    await expect(signaler).toHaveAttribute('aria-expanded', 'true');
    const motif = problemes.getByLabel('Motif (obligatoire)');
    await expect(motif).toBeFocused();
    await problemes.getByRole('button', { name: 'Confirmer' }).click();
    await expect(problemes.getByText('Ce champ est obligatoire : écrivez-y une réponse avant de confirmer.')).toBeVisible();
    await verifierLAccessibilite(page, 'Dossier de santé — motif d’erreur manquant');
    await motif.fill('Consigné au mauvais dossier');
    await problemes.getByRole('button', { name: 'Confirmer' }).click();
    await expect(page.getByRole('status').filter({ hasText: 'Erreur signalée.' })).toBeAttached();
    await expect(motif).toHaveCount(0);

    const medication = volet(page, 'Profil médicamenteux');
    const arreter = medication.getByRole('button', { name: 'Arrêter « Tiotropium 18 µg, inhalateur »', exact: true });
    await arreter.click();
    await expect(medication.getByText(/Pourquoi « .+ » est-il arrêté \?/)).toBeVisible();
    await medication.getByRole('button', { name: 'Annuler' }).click();
    await expect(arreter).toBeFocused();

    expect(envois).toEqual(['/problemes/p1/erreur {"motif":"Consigné au mauvais dossier"}']);
    expect(fenetres).toEqual([]);
  });

  test('l’autocomplétion des produits est utilisable au clavier et annoncée', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);
    await page.getByRole('button', { name: 'Consigner un médicament' }).click();

    const champ = page.getByRole('combobox', { name: 'Médicament' });
    // Deux caractères ne proposent rien : en deçà, la liste est trop longue pour être lue, et on
    // finit par choisir la première ligne — le geste que l'autocomplétion devait éviter.
    await champ.fill('me');
    await expect(page.getByRole('listbox', { name: 'Produits proposés' })).toHaveCount(0);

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

  test('les gestes sur une équipe s’ouvrent dans le flux, nommés par l’équipe, sans fenêtre du navigateur', async ({ page }) => {
    const fenetres: string[] = [];
    page.on('dialog', (fenetre) => {
      fenetres.push(fenetre.message());
      void fenetre.dismiss();
    });
    const envois: string[] = [];
    page.on('request', (requete) => {
      if (requete.method() !== 'GET' && requete.url().includes('/api/organisation/equipes/')) {
        envois.push(`${requete.method()} ${new URL(requete.url()).pathname} ${requete.postData() ?? ''}`);
      }
    });
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/organisation');

    const ajouter = page.getByRole('button', { name: 'Ajouter un membre à « Équipe de télésuivi A »' });
    await ajouter.click();
    const identifiant = page.getByLabel('Identifiant à ajouter à « Équipe de télésuivi A » (obligatoire)');
    await expect(identifiant).toBeFocused();
    await page.getByRole('button', { name: 'Ajouter le membre' }).click();
    await expect(page.getByText('Ce champ est obligatoire : écrivez-y une réponse avant de confirmer.')).toBeVisible();
    await expect(identifiant).toHaveAttribute('aria-invalid', 'true');
    await verifierLAccessibilite(page, 'Organisation — membre à ajouter, champ manquant');

    await page.getByRole('button', { name: 'Annuler' }).click();
    await expect(ajouter).toBeFocused();

    await ajouter.click();
    await identifiant.fill('inf.lavoie');
    await page.getByRole('button', { name: 'Ajouter le membre' }).click();
    await expect(page.getByRole('status').filter({ hasText: 'Membre ajouté.' })).toBeAttached();
    await expect(identifiant).toHaveCount(0);

    await page.getByRole('button', { name: 'Désactiver « Équipe de télésuivi A »' }).click();
    await expect(page.getByText(/Elle cessera de recevoir des tâches/)).toBeFocused();
    await verifierLAccessibilite(page, 'Organisation — désactivation à confirmer');
    await page.getByRole('button', { name: 'Confirmer la désactivation' }).click();
    await expect(page.getByRole('status').filter({ hasText: 'Équipe désactivée.' })).toBeAttached();

    expect(envois).toEqual([
      'POST /api/organisation/equipes/e1/membres {"membre":"inf.lavoie"}',
      'POST /api/organisation/equipes/e1/desactivation {}',
    ]);
    expect(fenetres).toEqual([]);
  });
});
