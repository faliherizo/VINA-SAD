import { Browser, Locator, Page, expect, test } from '@playwright/test';

import DONNEES from './donnees/section-04.json' with { type: 'json' };
import COMPTES from './donnees/comptes-ovh.json' with { type: 'json' };
import { ecrireParLApi, statutDUnEffacement } from './librairie/api-ovh';
import { EXECUTION, casOvh, ouvrir, seConnecter, suffixe, trouverDansLesPages } from './librairie/ovh';

/**
 * Campagne OVH, section 4 (campagne-ovh.md) : documentation clinique. Une note ou un plan inscrit au dossier de
 * démonstration n'en sort plus — un dossier clinique ne s'efface pas — : leur texte porte le suffixe de l'exécution,
 * et un seul plan est ouvert par exécution. Les brouillons sont supprimés avant la fin du cas.
 */

const texte = (valeur: unknown): string => String(valeur);
const USAGER = DONNEES.usagerDeDemonstration;
const PLAN = DONNEES.plan;
const TITRE_DU_PLAN = suffixe(PLAN.titre);

const notes = (page: Page): Locator => page.getByRole('region', { name: 'Interventions réalisées' });
const signature = (page: Page): Locator => page.getByRole('region', { name: 'Signature' });

async function ouvrirLeDossier(page: Page, onglet: string): Promise<void> {
  await page.goto(`/usagers/${USAGER.identifiant}/${onglet}`, { waitUntil: 'domcontentloaded' });
  await expect(page.getByRole('heading', { level: 1, name: USAGER.nom })).toBeVisible();
  await page.waitForLoadState('networkidle');
  if (onglet === 'notes-et-formulaires') await attendreLesNotes(page);
}

/** Les types de note permis arrivent après le titre : sans eux, l'écran dit encore « aucun type permis ». */
async function attendreLesNotes(page: Page): Promise<void> {
  await expect(notes(page).getByRole('combobox', { name: 'Nature', exact: true }).locator('option')).not.toHaveCount(0);
  await page.waitForLoadState('networkidle');
}

/** La note du cas, repérée par son texte suffixé : le dossier de démonstration en accumule d'une exécution à l'autre. */
/** L'état du brouillon, et non le décompte du pied de pagination, qui est lui aussi un `p.etat` à rôle `status`. */
const etatDuBrouillon = (page: Page): Locator => notes(page).locator('p.etat[role="status"]:not(nav.pagination p)');

const laNote = (page: Page, contenu: string): Locator => notes(page).getByRole('listitem').filter({ hasText: contenu });

/**
 * Les notes viennent par pages de dix, les plus récentes d'abord (ADR-0205) : une note datée de la veille passe
 * derrière celles du jour dès que les exécutions s'accumulent. On avance de page en page jusqu'à la voir.
 */
async function chargerJusquALaNote(page: Page, contenu: string): Promise<void> {
  await expect(notes(page).getByRole('listitem').first()).toBeVisible();
  await trouverDansLesPages(notes(page), laNote(page, contenu));
}

async function inscrireUneNote(page: Page, contenu: string): Promise<void> {
  await notes(page).getByRole('textbox', { name: 'Ce qui a été fait' }).fill(contenu);
  await notes(page).getByRole('button', { name: 'Inscrire la note' }).click();
  await expect(laNote(page, contenu).first()).toBeVisible();
}

/** Le type de note « Appel téléphonique », tel que l'API le nomme pour l'intervenante connectée. */
async function typeDAppel(page: Page): Promise<string> {
  const reponse = await page.request.get('/api/interventions/types-permis');
  const types = (await reponse.json()) as { identifiant: string; libelle: string }[];
  const appel = types.find((type) => type.libelle === 'Appel téléphonique');
  expect(appel, 'le type « Appel téléphonique » est permis à l’infirmière').toBeDefined();
  return appel?.identifiant ?? '';
}

/**
 * La confirmation n'est demandée qu'au-delà de la fenêtre de réauthentification de l'établissement : une session
 * fraîchement ouverte signe sans elle.
 */
async function confirmerSonIdentiteAuBesoin(page: Page): Promise<void> {
  const boite = page.getByRole('dialog', { name: 'Confirmez votre identité' });
  // La boîte ne s'ouvre qu'au refus du serveur (403), parfois plusieurs secondes après le clic : on attend soit
  // elle, soit une écriture acceptée, qui dit qu'aucune confirmation n'était requise.
  const demandee = boite.waitFor({ timeout: 15_000 }).then(() => true, () => false);
  const acceptee = page.waitForResponse((reponse) => reponse.request().method() !== 'GET'
    && reponse.url().includes('/api/') && reponse.status() < 400, { timeout: 15_000 }).then(() => false, () => false);
  if (!(await Promise.race([demandee, acceptee]))) return;
  await boite.getByLabel('Mot de passe').fill(COMPTES.motDePasse);
  await boite.getByRole('button', { name: 'Confirmer' }).click();
  await expect(boite).toBeHidden();
}

/** Ouvre le plan de l'exécution, et le crée s'il n'existe pas encore : un seul plan par exécution. */
async function lirePlanDeLExecution(page: Page): Promise<void> {
  await ouvrirLeDossier(page, 'plans');
  const lire = page.getByRole('button', { name: `Lire le plan ${TITRE_DU_PLAN}` });
  if (!(await lire.isVisible())) {
    await page.getByRole('button', { name: 'Ouvrir un plan' }).click();
    const formulaire = page.getByRole('form', { name: 'Nouveau plan' });
    await formulaire.getByLabel('Type de plan').selectOption({ label: PLAN.type });
    await formulaire.getByLabel('Titre du plan').fill(TITRE_DU_PLAN);
    await formulaire.getByLabel('Problématique').fill(PLAN.problematique);
    await formulaire.getByLabel('Objectif').fill(PLAN.objectif);
    await formulaire.getByLabel('Moyens et interventions').fill(PLAN.moyens);
    await formulaire.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(page.getByRole('status').filter({ hasText: `Plan « ${TITRE_DU_PLAN} » affiché.` })).toBeVisible();
    return;
  }
  await lire.click();
  await expect(page.getByRole('heading', { level: 2, name: TITRE_DU_PLAN })).toBeVisible();
}

/** Supprime les brouillons du cas, celui-ci comme ceux qu'une exécution interrompue aurait laissés. */
async function supprimerLesBrouillons(page: Page, debut: string): Promise<void> {
  const reprendre = notes(page).getByRole('button', { name: new RegExp(`^Reprendre le brouillon « ${debut}`) });
  for (let essai = 0; essai < 10 && (await reprendre.count()) > 0; essai++) {
    const avant = await reprendre.count();
    await reprendre.first().click();
    await notes(page).getByRole('button', { name: 'Supprimer le brouillon' }).click();
    await expect(reprendre).toHaveCount(avant - 1);
  }
}

const QUESTIONNAIRE = DONNEES.questionnaire;
const TITRE_DU_QUESTIONNAIRE = suffixe(QUESTIONNAIRE.titre);
const CODE_SAISI = `${QUESTIONNAIRE.codeSaisi} ${EXECUTION.toLowerCase()}`;
const CODE_NORMALISE = `${QUESTIONNAIRE.codeSaisi}-${EXECUTION}`.toUpperCase();
const echapper = (valeur: string): string => valeur.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');

/** Ouvre le questionnaire de l'exécution dans l'éditeur du pilotage. */
async function editerLeQuestionnaire(page: Page): Promise<Locator> {
  await ouvrir(page, '/questionnaires', 'Questionnaires');
  await page.waitForLoadState('networkidle');
  await page.getByRole('region', { name: 'Brouillons de questionnaires' })
    .getByRole('button', { name: new RegExp(`^${echapper(TITRE_DU_QUESTIONNAIRE)}`) }).click();
  const editeur = page.getByRole('region', { name: 'Édition du questionnaire' });
  await expect(editeur.getByRole('heading', { level: 2, name: TITRE_DU_QUESTIONNAIRE })).toBeVisible();
  return editeur;
}

/**
 * Les brouillons jamais publiés que des exécutions interrompues ont laissés s'abandonnent (US-608) : sans version,
 * rien ne les référence. Ceux qui ont publié restent — des fiches remplies au dossier pointent leurs versions.
 */
async function abandonnerLesBrouillonsLaisses(page: Page): Promise<void> {
  const lus = (await (await page.request.get('/api/questionnaires?taille=200')).json()) as { elements: { code: string }[] };
  const laisses = lus.elements.map(({ code }) => code)
    .filter((code) => code.startsWith(`${QUESTIONNAIRE.codeSaisi.toUpperCase()}-`) && code !== CODE_NORMALISE);
  for (const code of laisses) {
    const versions = (await (await page.request.get(`/api/questionnaires/${encodeURIComponent(code)}/versions`)).json()) as unknown[];
    if (versions.length === 0) {
      expect(await statutDUnEffacement(page, `/api/questionnaires/${encodeURIComponent(code)}`), code).toBe(204);
    }
  }
}

const formulaires = (page: Page): Locator => page.getByRole('region', { name: 'Formulaires cliniques' });

/** Ouvre, au dossier de démonstration, la saisie du formulaire publié par l'exécution. */
async function ouvrirLaSaisie(page: Page): Promise<Locator> {
  await ouvrirLeDossier(page, 'notes-et-formulaires');
  const section = formulaires(page);
  await abandonnerLesSaisies(section);
  const choix = section.getByLabel('Formulaire à remplir');
  // L'option porte la version en vigueur : « Titre (version 2) ».
  const option = choix.locator('option', { hasText: TITRE_DU_QUESTIONNAIRE });
  await choix.selectOption({ label: (await option.textContent())?.trim() ?? TITRE_DU_QUESTIONNAIRE });
  await section.getByRole('button', { name: 'Ouvrir la saisie' }).click();
  await expect(section.getByRole('heading', { name: new RegExp(echapper(TITRE_DU_QUESTIONNAIRE)) })).toBeVisible();
  return section;
}

/** Abandonne les saisies en cours du formulaire de l'exécution : chaque cas part d'une saisie neuve. */
async function abandonnerLesSaisies(section: Locator): Promise<void> {
  const reprendre = section.getByRole('button', { name: `Reprendre la saisie ${TITRE_DU_QUESTIONNAIRE}` });
  for (let essai = 0; essai < 10 && (await reprendre.count()) > 0; essai++) {
    const avant = await reprendre.count();
    await reprendre.first().click();
    await section.getByRole('button', { name: 'Abandonner la saisie' }).click();
    await expect(reprendre).toHaveCount(avant - 1);
  }
}

/**
 * Retire les versions publiées par l'exécution : le formulaire de l'exécution ne s'offre plus aux intervenantes de
 * la démonstration. Les fiches déjà remplies gardent leur version.
 */
async function retirerLesVersions(browser: Browser): Promise<void> {
  const contexte = await browser.newContext();
  const page = await contexte.newPage();
  try {
    await seConnecter(page, 'pilote');
    const editeur = await editerLeQuestionnaire(page).catch(() => null);
    if (!editeur) return;
    const version = editeur.locator('[id$="-retrait-version"]');
    if (!(await version.isVisible())) return;
    for (const option of await version.locator('option').allTextContents()) {
      if (!/^Version \d+/.test(option.trim())) continue;
      await version.selectOption({ label: option.trim() });
      await editeur.locator('[id$="-retrait-motif"]').fill(`Fin de la campagne OVH ${EXECUTION}`);
      await editeur.locator('[id$="-retirer-version"]').click();
      await expect(editeur.getByText(/Version \d+ retirée\./).first()).toBeVisible();
    }
  } finally {
    await contexte.close();
  }
}

const planAffiche = (page: Page): Locator => page.getByRole('region', { name: TITRE_DU_PLAN });

test.afterAll(async ({ browser }) => {
  if (process.env['OVH_GARDER_LES_VERSIONS'] === '1') return;
  await retirerLesVersions(browser);
});

test.describe('Campagne OVH — section 4 : documentation clinique', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'intervenante');
  });

  casOvh(DONNEES, 'OVH-4.1-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrirLeDossier(page, 'notes-et-formulaires');
    await dire('types');
    await notes(page).scrollIntoViewIfNeeded();
    await expect(notes(page)).toContainText(texte(donnees['aide']));
    await dire('nature');
    await notes(page).getByRole('combobox', { name: 'Nature', exact: true }).selectOption({ label: texte(donnees['nature']) });
    await notes(page).getByRole('combobox', { name: 'Service', exact: true }).selectOption({ label: texte(donnees['service']) });
    await dire('duree');
    await notes(page).getByLabel('Durée (min)').fill(texte(donnees['duree']));
    const contenu = suffixe(texte(donnees['texte']));
    await dire('texte');
    await inscrireUneNote(page, contenu);
    await dire('inscrite');
    await expect(notes(page).getByRole('status').first()).toContainText(texte(donnees['inscrite']));
    await expect(laNote(page, contenu)).toContainText(`${texte(donnees['duree'])} min`);
    await expect(laNote(page, contenu)).toContainText(texte(donnees['service']));
    await expect(notes(page).getByRole('textbox', { name: 'Ce qui a été fait' })).toHaveValue('');
  });

  casOvh(DONNEES, 'OVH-4.5-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrirLeDossier(page, 'notes-et-formulaires');
    await supprimerLesBrouillons(page, texte(donnees['texte']));
    const contenu = suffixe(texte(donnees['texte']));
    const saisie = notes(page).getByRole('textbox', { name: 'Ce qui a été fait' });
    await dire('saisir');
    await saisie.fill(contenu);
    await expect(etatDuBrouillon(page)).toContainText(texte(donnees['enregistre']), { timeout: 15_000 });
    await dire('recharger');
    await page.reload();
    await attendreLesNotes(page);
    const brouillons = notes(page).getByRole('region', { name: 'Mes brouillons' });
    await dire('brouillons');
    await brouillons.scrollIntoViewIfNeeded();
    await expect(brouillons).toContainText(contenu);
    await dire('reprendre');
    await brouillons.getByRole('button', { name: `Reprendre le brouillon « ${contenu} »` }).click();
    await expect(saisie).toHaveValue(contenu);
    await expect(etatDuBrouillon(page)).toContainText(texte(donnees['repris']));
    await dire('supprimer');
    await notes(page).getByRole('button', { name: 'Supprimer le brouillon' }).click();
    await expect(etatDuBrouillon(page)).toContainText(texte(donnees['supprime']));
    await expect(notes(page).getByText(contenu)).toHaveCount(0);
  });

  casOvh(DONNEES, 'OVH-4.6-1', async ({ page, donnees, dire }) => {
    const contenu = suffixe(texte(donnees['texteDeLaNote']));
    // La tournée consigne l'heure réelle de la visite; l'écran de bureau, lui, date la note de sa saisie.
    const hier = new Date(Date.now() - 26 * 3_600_000).toISOString();
    await ecrireParLApi(page, `/api/interventions/usagers/${USAGER.identifiant}`,
      { type: await typeDAppel(page), resume: contenu, dureeMinutes: 20, realiseeA: hier });
    await dire('ouvrir');
    await ouvrirLeDossier(page, 'notes-et-formulaires');
    await chargerJusquALaNote(page, contenu);
    // Une reprise retrouve aussi la note de la première tentative, au même suffixe : la plus récente suffit.
    const note = laNote(page, contenu).first();
    await dire('tardive');
    await note.scrollIntoViewIfNeeded();
    await expect(note).toContainText(texte(donnees['tardive']));
    await dire('addenda');
    await note.getByRole('button', { name: /Ajouter un addenda/ }).click();
    const dialogue = page.getByRole('dialog', { name: 'Ajouter un addenda' });
    await expect(dialogue.getByRole('button', { name: 'Ajouter l’addenda' })).toBeDisabled();
    const addenda = suffixe(texte(donnees['addenda']));
    await dire('texte');
    await dialogue.getByRole('textbox', { name: 'Texte de l’addenda' }).fill(addenda);
    await dialogue.getByRole('button', { name: 'Ajouter l’addenda' }).click();
    await expect(dialogue).toBeHidden();
    await dire('resultat');
    await expect(note.getByRole('list', { name: 'Addenda de la note' })).toContainText(addenda);
    await expect(note).toContainText(contenu);
  });

  casOvh(DONNEES, 'OVH-4.7-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrirLeDossier(page, 'notes-et-formulaires');
    const contenu = suffixe(texte(donnees['texteDeLaNote']));
    const rectifie = suffixe(texte(donnees['texteRectifie']));
    await dire('inscrire');
    await inscrireUneNote(page, contenu);
    await dire('rectifier');
    await laNote(page, contenu).first().getByRole('button', { name: /Rectifier/ }).click();
    const dialogue = page.getByRole('dialog', { name: 'Rectifier la note' });
    await expect(dialogue).toContainText(contenu);
    await dire('texte');
    await dialogue.getByRole('textbox', { name: 'Texte rectifié' }).fill(rectifie);
    await dialogue.getByRole('textbox', { name: /Motif de la rectification/ }).fill(texte(donnees['motif']));
    await dire('confirmer');
    await dialogue.getByRole('button', { name: 'Rectifier' }).click();
    await expect(dialogue).toBeHidden();
    const rectification = laNote(page, rectifie);
    await dire('resultat');
    await expect(rectification).toContainText(texte(donnees['motif']));
    await expect(rectification).toContainText(COMPTES.comptes.intervenante.identifiant);
    await expect(laNote(page, contenu).first()).toBeVisible();
  });

  casOvh(DONNEES, 'OVH-4.2-1', async ({ page, donnees, dire }) => {
    await dire('plan');
    await lirePlanDeLExecution(page);
    await expect(planAffiche(page)).toContainText(PLAN.objectif);
    await dire('reviser');
    await planAffiche(page).getByRole('button', { name: 'Réviser le plan' }).click();
    const revision = page.getByRole('form', { name: /^Version \d+ du plan$/ });
    await revision.getByLabel('Motif de la révision').fill(texte(donnees['motif']));
    await dire('objectif');
    await revision.getByLabel('Objectif').first().fill(texte(donnees['objectifRevise']));
    await dire('echeance');
    const echeance = new Date(Date.now() + Number(donnees['echeanceEnJours']) * 86_400_000).toISOString().slice(0, 10);
    await revision.getByLabel(/^Échéance/).first().fill(echeance);
    await revision.getByLabel(/^Résultat attendu/).first().fill(texte(donnees['resultatAttendu']));
    await dire('enregistrer');
    await revision.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(revision).toBeHidden();
    const chronologie = planAffiche(page).getByRole('list', { name: 'Chronologie' });
    await expect(chronologie.getByRole('listitem')).toHaveCount(2);
    await expect(chronologie).toContainText(texte(donnees['motif']));
    await dire('affichee');
    await expect(planAffiche(page)).toContainText(texte(donnees['objectifRevise']));
    await expect(planAffiche(page)).toContainText(texte(donnees['resultatAttendu']));
    await dire('version1');
    await chronologie.getByRole('button', { name: 'Lire la version 1' }).click();
    await expect(planAffiche(page)).toContainText(PLAN.objectif);
  });

  casOvh(DONNEES, 'OVH-4.8-1', async ({ page, donnees, dire }) => {
    await dire('plan');
    await lirePlanDeLExecution(page);
    await signature(page).scrollIntoViewIfNeeded();
    await expect(signature(page)).toContainText(new RegExp(texte(donnees['aSigner'])));
    await dire('signer');
    await signature(page).getByRole('button', { name: 'Signer le document' }).click();
    await confirmerSonIdentiteAuBesoin(page);
    await dire('signe');
    await expect(signature(page)).toContainText(texte(donnees['signe']));
    await expect(signature(page)).toContainText(`Signature faite par ${COMPTES.comptes.intervenante.identifiant}`);
    await expect(signature(page)).toContainText(texte(donnees['empreinte']));
    await dire('verifier');
    await signature(page).getByRole('button', { name: 'Vérifier la signature' }).click();
    await expect(signature(page)).toContainText(texte(donnees['verifiee']));
    await expect(signature(page)).toContainText(texte(donnees['sceau']));
  });

  casOvh(DONNEES, 'OVH-4.11-1', async ({ page, donnees, dire }) => {
    await dire('plan');
    await lirePlanDeLExecution(page);
    await dire('reviser');
    await planAffiche(page).getByRole('button', { name: 'Réviser le plan' }).click();
    const revision = page.getByRole('form', { name: /^Version \d+ du plan$/ });
    const numero = /Version (\d+)/.exec((await revision.getByRole('heading').first().textContent()) ?? '')?.[1] ?? '';
    await revision.getByLabel('Motif de la révision').fill(texte(donnees['motif']));
    await dire('cesser');
    await revision.getByLabel('État').first().selectOption({ label: 'Cessé' });
    await revision.getByLabel('Motif de cessation').first().fill(texte(donnees['motifDeCessation']));
    await dire('ajouter');
    await revision.getByRole('button', { name: 'Ajouter un élément' }).click();
    const nouveau = revision.getByRole('group', { name: /\(nouveau\)/ }).last();
    await nouveau.getByLabel('Problématique').fill(texte(donnees['nouvelleProblematique']));
    await nouveau.getByLabel('Objectif').fill(texte(donnees['nouvelObjectif']));
    await nouveau.getByLabel('Moyens et interventions').fill(texte(donnees['nouveauxMoyens']));
    await dire('enregistrer');
    await revision.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(revision).toBeHidden();
    // La liste des versions se recharge après l'enregistrement : on attend la version du cas avant de comparer.
    const recente = page.getByLabel('Version la plus récente').locator('option', { hasText: new RegExp(`^\\s*Version ${numero}\\b`) });
    await expect(recente).toHaveCount(1);
    await dire('comparer');
    await page.getByLabel('Version la plus ancienne').selectOption({ label: 'Version 1' });
    await page.getByLabel('Version la plus récente').selectOption({ label: (await recente.textContent())?.trim() ?? '' });
    await page.getByRole('button', { name: 'Comparer' }).click();
    const changements = page.locator('.changements');
    await dire('changements');
    await changements.scrollIntoViewIfNeeded();
    await expect(changements).toContainText(/ajout/i);
    await expect(changements).toContainText(/cess/i);
    await expect(changements).toContainText(texte(donnees['nouvelObjectif']));
  });
});

test.describe('Campagne OVH — section 4 : questionnaires (pilotage)', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'pilote');
  });

  casOvh(DONNEES, 'OVH-4.3-1', async ({ page, donnees, dire }) => {
    await abandonnerLesBrouillonsLaisses(page);
    await dire('ouvrir');
    await ouvrir(page, '/questionnaires', 'Questionnaires');
    const creation = page.getByRole('region', { name: "Création d'un questionnaire" });
    const saisirLeCode = async (): Promise<void> => {
      // Le bouton ouvre et ferme la création : on ne l'actionne que si elle est fermée.
      if (!(await creation.isVisible())) await page.getByRole('button', { name: 'Nouveau questionnaire' }).click();
      await creation.getByRole('textbox', { name: /^Code/ }).fill(CODE_SAISI);
      await expect(creation.getByRole('textbox', { name: /^Code/ })).toHaveValue(CODE_NORMALISE);
      await creation.getByRole('textbox', { name: 'Titre' }).fill(TITRE_DU_QUESTIONNAIRE);
    };
    await page.waitForLoadState('networkidle');
    const brouillons = page.getByRole('region', { name: 'Brouillons de questionnaires' });
    // Une reprise du cas retrouve le brouillon créé par la tentative précédente : elle ne le recrée pas.
    await dire('creer');
    if (!(await brouillons.getByText(CODE_NORMALISE, { exact: true }).isVisible())) {
      await saisirLeCode();
      await creation.getByRole('button', { name: 'Créer le brouillon' }).click();
      await expect(page.getByRole('region', { name: 'Édition du questionnaire' })
        .getByRole('heading', { level: 2, name: TITRE_DU_QUESTIONNAIRE })).toBeVisible();
    }
    await dire('doublon');
    await saisirLeCode();
    await expect(creation).toContainText(texte(donnees['doublon']));
    await expect(creation.getByRole('button', { name: 'Créer le brouillon' })).toBeDisabled();

    await dire('annuler');
    await creation.getByRole('button', { name: 'Annuler' }).click();

    await dire('editer');
    const editeur = await editerLeQuestionnaire(page);
    await dire('destination');
    await editeur.locator('summary', { hasText: 'Destination' }).click();
    await editeur.getByRole('radio', { name: QUESTIONNAIRE.destination }).check();
    await editeur.getByRole('button', { name: 'Enregistrer la destination' }).click();
    const rangees = editeur.locator('ol.questions > li.question');
    await dire('questions');
    for (const question of (await rangees.count()) === 0 ? QUESTIONNAIRE.questions : []) {
      await editeur.getByRole('button', { name: 'Ajouter une question' }).click();
      const rangee = rangees.last();
      await rangee.getByRole('textbox', { name: 'Code', exact: true }).fill(question.code);
      await rangee.getByRole('textbox', { name: /^Libellé/ }).fill(question.libelle);
      await rangee.getByRole('combobox', { name: 'Type', exact: true }).selectOption({ label: question.type });
      if (question.preremplir) {
        await rangee.getByRole('combobox', { name: 'Préremplir depuis le dossier' }).selectOption({ label: question.preremplir });
      }
    }
    await dire('enregistrer');
    await editeur.getByRole('button', { name: 'Enregistrer le brouillon' }).click();
    await expect(page.getByText('Questionnaire enregistré.').first()).toBeVisible();
    await page.waitForLoadState('networkidle');
    // L'éditeur se recharge après l'enregistrement : l'ajout se refait tant que la validation n'est pas apparue.
    const codeDeValidation = editeur.locator('[id$="-validation-code-0"]');
    await dire('validation');
    await expect(async () => {
      if (!(await codeDeValidation.isVisible())) await editeur.locator('[id$="-ajouter-validation"]').click();
      await expect(codeDeValidation).toBeVisible({ timeout: 2_000 });
    }).toPass({ timeout: 20_000 });
    await codeDeValidation.fill(QUESTIONNAIRE.validation.code);
    await editeur.locator('[id$="-validation-expression-0"]').fill(QUESTIONNAIRE.validation.expression);
    await editeur.locator('[id$="-validation-message-0"]').fill(QUESTIONNAIRE.validation.message);
    await editeur.locator('[id$="-validation-question-0"]').selectOption(QUESTIONNAIRE.validation.question);
    await dire('structure');
    await editeur.locator('[id$="-enregistrer-structure"]').click();
    await expect(page.getByText(texte(donnees['structure'])).first()).toBeVisible();
  });

  casOvh(DONNEES, 'OVH-4.10-1', async ({ page, donnees, dire }) => {
    await dire('editer');
    const editeur = await editerLeQuestionnaire(page);
    await dire('essayer');
    await editeur.getByRole('button', { name: 'Essayer le brouillon' }).click();
    const essai = editeur.locator('.essai');
    await dire('saisir');
    await essai.getByLabel(QUESTIONNAIRE.questions[0].libelle).fill(texte(donnees['nomDEssai']));
    await essai.getByLabel(QUESTIONNAIRE.questions[1].libelle).fill(texte(donnees['systoliqueIncoherente']));
    await essai.getByLabel(QUESTIONNAIRE.questions[2].libelle).fill(texte(donnees['diastoliqueIncoherente']));
    await dire('verifier');
    await editeur.locator('[id$="-verifier"]').click();
    const verdict = editeur.locator('[id$="-verdict"]');
    await expect(verdict).toContainText(QUESTIONNAIRE.validation.message);

    await dire('publier');
    await editeur.getByRole('button', { name: 'Publier une version' }).click();
    await expect(editeur.locator('strong').filter({ hasText: /^Version 1$/ })).toBeVisible();
    await dire('corriger');
    await editeur.locator('ol.questions > li.question').nth(1).getByRole('textbox', { name: /^Libellé/ })
      .fill(texte(donnees['libelleCorrige']));
    await editeur.getByRole('button', { name: 'Enregistrer le brouillon' }).click();
    await expect(page.getByText('Questionnaire enregistré.').first()).toBeVisible();
    await dire('publier2');
    await editeur.getByRole('button', { name: 'Publier une version' }).click();
    await expect(editeur.locator('strong').filter({ hasText: /^Version 2$/ })).toBeVisible();
    await dire('retirer');
    await editeur.getByLabel('Version à retirer').selectOption({ label: 'Version 1' });
    await editeur.locator('[id$="-retrait-motif"]').fill(suffixe(texte(donnees['motifRetrait'])));
    await editeur.getByRole('button', { name: 'Retirer la version' }).click();
    await expect(editeur.getByText('Version 1 retirée.').first()).toBeVisible();
    await expect(editeur.getByRole('listitem').filter({ hasText: suffixe(texte(donnees['motifRetrait'])) })).toBeVisible();
  });
});

test.describe('Campagne OVH — section 4 : formulaires au dossier', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'intervenante');
  });

  casOvh(DONNEES, 'OVH-4.4-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    const saisie = await ouvrirLaSaisie(page);
    await dire('prerempli');
    await expect(saisie.getByRole('textbox', { name: new RegExp(`^${echapper(QUESTIONNAIRE.questions[0].libelle)}`) }))
      .toHaveValue(new RegExp(texte(donnees['nomPrerempli'])));
    await expect(saisie).toContainText(texte(donnees['provenance']));
    await dire('abandonner');
    await saisie.getByRole('button', { name: 'Abandonner la saisie' }).click();
    await expect(saisie.getByRole('button', { name: 'Abandonner la saisie' })).toHaveCount(0);
  });

  casOvh(DONNEES, 'OVH-4.3-2', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    const saisie = await ouvrirLaSaisie(page);
    const systolique = saisie.getByRole('textbox', { name: new RegExp(`^${echapper(texte(DONNEES['OVH-4.10-1'].libelleCorrige))}`) });
    const diastolique = saisie.getByRole('textbox', { name: new RegExp(`^${echapper(QUESTIONNAIRE.questions[2].libelle)}`) });
    await dire('diastolique');
    await diastolique.fill(texte(donnees['diastolique']));
    await saisie.getByRole('button', { name: 'Finaliser la fiche' }).click();
    await expect(saisie.getByRole('alert').first()).toBeVisible();
    await dire('incoherente');
    await systolique.fill(texte(donnees['systoliqueIncoherente']));
    await saisie.getByRole('button', { name: 'Finaliser la fiche' }).click();
    await expect(saisie.getByRole('alert').first()).toContainText(QUESTIONNAIRE.validation.message);
    await dire('corriger');
    await systolique.fill(texte(donnees['systolique']));
    await saisie.getByRole('button', { name: 'Finaliser la fiche' }).click();
    await expect(saisie.getByRole('status').first()).toContainText(`Fiche « ${TITRE_DU_QUESTIONNAIRE} » ${texte(donnees['finalisee'])}`);
    await expect(saisie.getByRole('heading', { name: 'Fiches remplies' })).toBeVisible();
    await expect(saisie).not.toContainText('Aucune fiche remplie pour cette personne.');
  });
});

test.describe('Campagne OVH — section 4 : ciblage et circuit de signatures', () => {
  casOvh(DONNEES, 'OVH-4.9-1', async ({ page, donnees, dire }) => {
    const type = texte(donnees['type']);
    const cibler = async (contexte: string | null): Promise<void> => {
      await seConnecter(page, 'pilote');
      await ouvrir(page, '/parametrage/types-de-plan', 'Types et gabarits de plan');
      const formulaire = page.getByRole('form', { name: 'Cibler un type' });
      await formulaire.getByLabel('Type de plan').selectOption({ label: type });
      const contextes = formulaire.getByRole('group', { name: /^Contextes d’intervention/ });
      for (const caseACocher of await contextes.getByRole('checkbox').all()) await caseACocher.uncheck();
      if (contexte) await contextes.getByRole('checkbox', { name: contexte }).check();
      // Les rôles s'offrent par le libellé de l'établissement, jamais par leur code.
      await expect(formulaire.getByRole('checkbox', { name: /ROLE_TS_/ })).toHaveCount(0);
      await formulaire.getByRole('button', { name: 'Enregistrer le ciblage' }).click();
    };
    const ciblage = (): Locator => page.getByRole('list', { name: 'Ciblage de chaque type de plan' })
      .getByRole('listitem').filter({ hasText: type });
    try {
      await dire('cibler');
      await cibler(texte(donnees['contexteCible']));
      await dire('ciblage');
      await ciblage().scrollIntoViewIfNeeded();
      await expect(ciblage()).not.toContainText(texte(donnees['proposeATous']));
      await expect(ciblage()).toContainText(texte(donnees['contexteCible']));

      await dire('ouvrir');
      await seConnecter(page, 'intervenante');
      await ouvrirLeDossier(page, 'plans');
      await page.getByRole('button', { name: 'Ouvrir un plan' }).click();
      const nouveau = page.getByRole('form', { name: 'Nouveau plan' });
      await expect(nouveau).toContainText(texte(donnees['pourquoi']));
      const contexte = nouveau.getByLabel("Contexte d'intervention (facultatif)");
      const types = nouveau.getByLabel('Type de plan').locator('option');
      await dire('teleconsultation');
      await contexte.selectOption({ label: texte(donnees['autreContexte']) });
      await expect(types.filter({ hasText: type })).toHaveCount(0);
      await dire('domicile');
      await contexte.selectOption({ label: texte(donnees['contexteCible']) });
      await expect(types.filter({ hasText: type })).toHaveCount(1);
      await dire('annuler');
      await nouveau.getByRole('button', { name: 'Annuler' }).click();
    } finally {
      await dire('retablir');
      await cibler(null);
      await expect(ciblage()).toContainText(texte(donnees['proposeATous']));
    }
  });

  casOvh(DONNEES, 'OVH-4.8-2', async ({ page, donnees, dire }) => {
    const publierLaRegle = async (avecCosignature: boolean): Promise<void> => {
      await seConnecter(page, 'administration');
      await ouvrir(page, '/signatures/regles', 'Règles de signature');
      const publication = page.getByRole('region', { name: 'Publier une version' });
      await publication.getByLabel('Type de document').selectOption({ label: texte(donnees['typeDeDocument']) });
      await publication.getByLabel('Règle visée').selectOption({ label: texte(donnees['typeDePlan']) });
      if (avecCosignature) {
        await publication.getByRole('button', { name: 'Ajouter une étape' }).click();
        await publication.getByLabel('Nature de l’étape').selectOption({ label: texte(donnees['nature']) });
        await publication.getByLabel('Rôle ou équipe').selectOption({ label: texte(donnees['groupe']) });
      }
      await publication.getByLabel('Motif du changement')
        .fill(suffixe(texte(donnees[avecCosignature ? 'motif' : 'motifDeRetour'])));
      await publication.getByRole('button', { name: 'Publier la version' }).click();
      const regleDuPti = page.getByRole('list', { name: `Règles de la matrice — ${texte(donnees['typeDeDocument'])}` })
        .getByRole('listitem').filter({ has: page.getByRole('heading', { name: texte(donnees['typeDePlan']) }) });
      // Le premier paragraphe dit la règle en vigueur; l'historique des versions suit.
      const enVigueur = regleDuPti.locator('p').first();
      if (avecCosignature) await expect(enVigueur).toContainText(texte(donnees['groupe']));
      else await expect(enVigueur).not.toContainText(texte(donnees['groupe']));
    };
    try {
      await dire('regle');
      await publierLaRegle(true);

      await dire('reviser');
      await seConnecter(page, 'intervenante');
      await lirePlanDeLExecution(page);
      await planAffiche(page).getByRole('button', { name: 'Réviser le plan' }).click();
      const revision = page.getByRole('form', { name: /^Version \d+ du plan$/ });
      await revision.getByLabel('Motif de la révision').fill(texte(donnees['motifDeRevision']));
      // Une révision sans changement est refusée : l'heure rend les moyens distincts d'une reprise à l'autre.
      await revision.getByLabel('Moyens et interventions').first()
        .fill(`${texte(donnees['moyensRevus'])} (${new Date().toISOString().slice(11, 19)})`);
      await revision.getByRole('button', { name: 'Enregistrer' }).click();
      await expect(revision).toBeHidden();
      await dire('signer');
      await signature(page).getByRole('button', { name: 'Signer le document' }).click();
      await confirmerSonIdentiteAuBesoin(page);
      await expect(signature(page)).toContainText(texte(donnees['enAttente']));

      await dire('file');
      await seConnecter(page, 'pilote');
      await ouvrir(page, '/signatures', 'Documents à cosigner ou à approuver');
      await page.getByRole('button', { name: new RegExp(`^Ouvrir ${echapper(TITRE_DU_PLAN)}`) }).first().click();
      await dire('cosigner');
      await signature(page).getByRole('button', { name: 'Cosigner' }).click();
      await confirmerSonIdentiteAuBesoin(page);
      await expect(signature(page)).toContainText(texte(donnees['cosigne']));
    } finally {
      await dire('retablir');
      await publierLaRegle(false);
    }
  });
});
