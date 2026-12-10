import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import {
  LARGEURS,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierLesCibles,
} from '../librairie/mise-en-page';
import { seConnecter } from '../librairie/connexion';

/**
 * Écrans du lot G : tâches, questionnaires et rapports (section 8 de l'avis).
 *
 * <p>Chacun est éprouvé sur trois points, dans cet ordre : il affiche ce qu'il doit, il
 * n'offre pas les gestes que le domaine refuserait, et il est utilisable sans souris ni vue —
 * l'accessibilité n'est pas un test séparé qu'on ajoute à la fin, c'est une propriété de chaque
 * écran, vérifiée là où l'écran l'est.
 */

const TACHE_A_FAIRE = {
  identifiant: 'c0000000-0000-4000-8000-000000000001',
  usager: '11111111-1111-4111-8111-111111111111',
  nomUsager: 'Tremblay, Louise',
  libelle: 'Rappeler pour la saturation',
  echeance: '2026-08-20T23:59:00Z',
  assigneA: 'inf.tremblay',
  equipeAssignee: null,
  etat: 'A_FAIRE',
  libelleEtat: 'À faire',
  origine: 'ALERTE',
  libelleOrigine: "Dérivée d'une alerte",
  enRetard: false,
  motifDeCloture: null,
  creePar: 'inf.tremblay',
  creeeA: '2026-08-18T09:00:00Z',
  // DYN-08 : les actions viennent du cycle de vie; ici, le cycle par défaut.
  etatDuCycle: 'A_FAIRE',
  transitions: [
    { code: 'DEMARRER', libelle: 'Démarrer', motifExige: false, realisationExigee: false },
    // Devis 5.7 : « Terminer » achève la tâche, et demande donc la note de réalisation.
    { code: 'TERMINER', libelle: 'Terminer', motifExige: false, realisationExigee: true },
    { code: 'ANNULER', libelle: 'Annuler', motifExige: true, realisationExigee: false },
  ],
  // Devis 2.7, 5.5 : règle de l'établissement, motif exigé par défaut.
  motifDeReassignationExige: true,
};

const TACHE_EN_RETARD = {
  ...TACHE_A_FAIRE,
  identifiant: 'c0000000-0000-4000-8000-000000000002',
  libelle: 'Récupérer l’oxymètre',
  echeance: '2026-08-10T23:59:00Z',
  origine: 'PARC',
  libelleOrigine: "Dérivée d'un appareil à récupérer ou en défaut",
  enRetard: true,
};

const TACHE_DE_LECTURE = {
  ...TACHE_A_FAIRE,
  identifiant: 'c0000000-0000-4000-8000-000000000003',
  libelle: 'Vérifier l’essoufflement rapporté',
  origine: 'INTERPRETATION',
  libelleOrigine: "Retenue d'une synthèse d'aide à l'interprétation",
};

const FILE_TACHES = {
  elements: [TACHE_A_FAIRE, TACHE_EN_RETARD, TACHE_DE_LECTURE],
  numeroPage: 0,
  taillePage: 25,
  total: 3,
};

test.describe('Tâches de suivi', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page, { taches: FILE_TACHES });
  });

  test('présente la file et signale le retard sur la ligne', async ({ page }) => {
    await page.goto('/taches');

    await expect(page.getByRole('heading', { name: 'Tâches de suivi' })).toBeVisible();

    const lignes = page.locator('tbody tr');
    await expect(lignes).toHaveCount(3);
    await expect(lignes.filter({ hasText: 'Récupérer l’oxymètre' })).toContainText('En retard');
  });

  test('nomme l’origine de chaque tâche, pour qu’on sache d’où elle vient', async ({ page }) => {
    await page.goto('/taches');

    await expect(page.getByText("Dérivée d'une alerte")).toBeVisible();
    await expect(page.getByText("Dérivée d'un appareil à récupérer ou en défaut")).toBeVisible();
  });

  test('dit pour qui chaque tâche est ouverte, et conduit là où l’on intervient', async ({
    page,
  }) => {
    /*
     * La file disait quoi faire et pour quand, jamais pour qui.
     *
     * « Rappeler pour la saturation » ne dit pas laquelle des trente personnes suivies presse : il
     * fallait ouvrir chaque tâche pour le savoir. Le nom décide de l'ordre dans lequel on travaille.
     */
    await page.goto('/taches');

    await expect(page.getByRole('columnheader', { name: 'Personne concernée' })).toBeVisible();

    const lien = page.getByRole('link', { name: 'Tremblay, Louise' }).first();
    await expect(lien).toBeVisible();
    await expect(lien).toHaveAttribute('href', /\/usagers\/11111111-1111-4111-8111-111111111111$/);
  });

  test('une tâche née d’une lecture conduit à l’aide à l’interprétation', async ({ page }) => {
    // Le geste attendu n'est pas le même : cette tâche demande de relire une lecture, non
    // d'ouvrir un dossier au début. La déposer en haut du dossier ferait chercher.
    await page.goto('/taches');

    const lignes = page.getByRole('row').filter({ hasText: 'Vérifier l’essoufflement' });
    await expect(lignes.getByRole('link')).toHaveAttribute('href', /\/sante#interpretation$/);
  });

  test('n’offre aucune suppression : une tâche s’annule avec un motif', async ({ page }) => {
    await page.goto('/taches');
    await expect(page.locator('tbody tr').first()).toBeVisible();

    await expect(page.getByRole('button', { name: /Supprimer/ })).toHaveCount(0);
    await expect(page.getByRole('button', { name: /Annuler… — Rappeler/ })).toBeVisible();
  });

  test('le formulaire d’ouverture est annoncé aux technologies d’assistance', async ({ page }) => {
    await page.goto('/taches');

    const declencheur = page.getByRole('button', { name: 'Ouvrir une tâche' });
    await expect(declencheur).toHaveAttribute('aria-expanded', 'false');

    await declencheur.click();

    await expect(declencheur).toHaveAttribute('aria-expanded', 'true');
    await expect(page.getByRole('region', { name: "Ouverture d'une tâche" })).toBeVisible();
  });

  test("respecte l'accessibilité WCAG 2.1 AA, formulaire ouvert compris", async ({ page }) => {
    await page.goto('/taches');
    await expect(page.locator('tbody tr').first()).toBeVisible();
    await verifierLAccessibilite(page, 'Tâches — liste');

    await page.getByRole('button', { name: 'Ouvrir une tâche' }).click();
    await expect(page.getByRole('region', { name: "Ouverture d'une tâche" })).toBeVisible();
    await verifierLAccessibilite(page, 'Tâches — formulaire ouvert');
  });
});

/**
 * DYN-08 — historique d'une tâche reprise d'avant sa conservation : l'ouverture, un pas
 * intermédiaire avec son motif, et le signalement d'un historique partiel.
 */
const HISTORIQUE_PARTIEL = {
  complet: false,
  transitions: [
    {
      nature: 'OUVERTURE',
      intervenantAvant: null,
      intervenantApres: null,
      de: null,
      libelleDe: null,
      vers: 'A_FAIRE',
      libelleVers: 'À faire',
      transition: null,
      libelleTransition: null,
      versionDuCycle: 1,
      auteur: 'inf.tremblay',
      survenueA: '2026-08-18T09:00:00Z',
      motif: null,
    },
    {
      nature: 'TRANSITION',
      intervenantAvant: null,
      intervenantApres: null,
      de: 'EN_COURS',
      libelleDe: 'En cours',
      vers: 'A_FAIRE',
      libelleVers: 'À faire',
      transition: 'RENVOYER',
      libelleTransition: 'Renvoyer à l’infirmière',
      versionDuCycle: 1,
      auteur: 'dr.gagnon',
      survenueA: '2026-08-19T14:30:00Z',
      motif: 'Posologie à préciser avant validation',
    },
    {
      // Devis 2.7, 5.5 : la réassignation est un pas de l'historique, de qui à qui, et pourquoi.
      nature: 'REASSIGNATION',
      intervenantAvant: 'inf.tremblay',
      intervenantApres: null,
      de: 'A_FAIRE',
      libelleDe: 'À faire',
      vers: 'A_FAIRE',
      libelleVers: 'À faire',
      transition: null,
      libelleTransition: null,
      versionDuCycle: 1,
      auteur: 'chef.equipe',
      survenueA: '2026-08-20T08:00:00Z',
      motif: 'Congé de l’infirmière',
    },
  ],
};

/**
 * Devis 2.7, 5.5 — la réassignation demande le motif que l'établissement exige, et le transmet.
 */
test.describe('Réassignation motivée d’une tâche', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page, { taches: FILE_TACHES });
  });

  test('le motif exigé est annoncé; sans lui, rien ne part; avec lui, il est transmis', async ({
    page,
  }) => {
    let corps: unknown = null;
    await page.route('**/api/taches/*/reassignation', async (route) => {
      corps = route.request().postDataJSON();
      await route.fulfill({ status: 204 });
    });
    await page.goto('/taches');
    await page.getByRole('button', { name: /^Réassigner… — Rappeler/ }).click();

    const dialogue = page.getByRole('dialog', { name: 'Réassigner la tâche' });
    await expect(dialogue).toBeVisible();
    const motif = dialogue.getByRole('textbox', { name: /Motif \(obligatoire\)/ });
    await expect(motif).toHaveAttribute('required', '');
    await expect(motif).toHaveAccessibleDescription(/consigné à l'historique/);
    const valider = dialogue.getByRole('button', { name: 'Réassigner', exact: true });

    // ADR-0203 : dès trois caractères, seules les personnes qui gèrent les tâches sont proposées.
    let saisie: string | null = null;
    await page.route('**/api/taches/porteurs?*', async (route) => {
      saisie = new URL(route.request().url()).searchParams.get('saisie');
      await route.fulfill({ json: [{ identifiant: 'inf.lavoie', nom: 'Marie Lavoie' }] });
    });
    const confierA = dialogue.getByRole('combobox', { name: 'Confier à' });
    await confierA.fill('la');
    await expect(dialogue.getByRole('status').filter({ hasText: 'au moins 3 caractères' })).toBeVisible();
    await confierA.fill('lav');
    const suggestion = dialogue.getByRole('option', { name: /Marie Lavoie/ });
    await expect(suggestion).toBeVisible();
    expect(saisie).toBe('lav');
    await verifierLAccessibilite(page, 'Tâches — réassignation, suggestions ouvertes');
    await confierA.press('ArrowDown');
    await confierA.press('Enter');
    await expect(confierA).toHaveValue('inf.lavoie');
    await expect(suggestion).toBeHidden();
    await expect(valider).toBeDisabled();
    await verifierLAccessibilite(page, 'Tâches — réassignation, motif manquant');

    await motif.fill('Congé de l’infirmière');
    await expect(valider).toBeEnabled();
    await valider.click();

    await expect(dialogue).toBeHidden();
    expect(corps).toEqual({ assigneA: 'inf.lavoie', motif: 'Congé de l’infirmière' });
  });

  test('là où l’établissement ne l’exige pas, le motif est facultatif', async ({ page }) => {
    await simulerLApi(page, {
      taches: { ...FILE_TACHES, elements: [{ ...TACHE_A_FAIRE, motifDeReassignationExige: false }] },
    });
    await page.goto('/taches');
    await page.getByRole('button', { name: /^Réassigner… — Rappeler/ }).click();

    const dialogue = page.getByRole('dialog', { name: 'Réassigner la tâche' });
    await expect(dialogue.getByRole('textbox', { name: /Motif \(facultatif\)/ })).not.toHaveAttribute(
      'required',
      '',
    );
    await dialogue.getByRole('combobox', { name: 'Confier à' }).fill('inf.lavoie');
    await expect(dialogue.getByRole('button', { name: 'Réassigner', exact: true })).toBeEnabled();
  });

  for (const { nom, largeur, hauteur } of LARGEURS) {
    test(`réassignation ouverte, sans débordement ni recouvrement — ${nom}`, async ({ page }) => {
      await page.setViewportSize({ width: largeur, height: hauteur });
      await page.goto('/taches');
      await page.getByRole('button', { name: /^Réassigner… — Rappeler/ }).click();
      await expect(page.getByRole('dialog', { name: 'Réassigner la tâche' })).toBeVisible();
      const ecran = `Tâches — réassignation (${nom})`;
      await verifierAucunDebordement(page, ecran);
      await verifierAucunRecouvrementGeneral(page, ecran);
      await verifierLesCibles(page, ecran);
    });
  }
});

test.describe('Historique d’une tâche (DYN-08)', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page, { taches: FILE_TACHES, historiqueTache: HISTORIQUE_PARTIEL });
  });

  test('chaque pas, dans l’ordre, avec son auteur et son motif; un historique partiel le dit', async ({
    page,
  }) => {
    await page.goto('/taches');
    const ligne = page.getByRole('row').filter({ hasText: 'Rappeler pour la saturation' });
    await ligne.getByRole('button', { name: /^Historique/ }).click();

    const dialogue = page.getByRole('dialog', { name: 'Historique de la tâche' });
    await expect(dialogue).toBeVisible();
    await expect(dialogue.getByText('Historique partiel')).toBeVisible();
    const pas = dialogue.getByRole('listitem');
    await expect(pas).toHaveCount(3);
    await expect(pas.nth(0)).toContainText('Ouverture');
    await expect(pas.nth(1)).toContainText('Renvoyer à l’infirmière');
    await expect(pas.nth(1)).toContainText('dr.gagnon');
    await expect(pas.nth(1)).toContainText('Motif : Posologie à préciser avant validation');
    // Devis 2.7, 5.5 : la réassignation dit de qui à qui — « l’équipe » quand personne n'est nommé.
    await expect(pas.nth(2)).toContainText('Réassignation');
    await expect(pas.nth(2)).toContainText('inf.tremblay');
    await expect(pas.nth(2)).toContainText('l’équipe');
    await expect(pas.nth(2)).toContainText('chef.equipe');
    await expect(pas.nth(2)).toContainText('Motif : Congé de l’infirmière');
    await verifierLAccessibilite(page, 'Tâches — historique ouvert');

    await page.keyboard.press('Escape');
    await expect(dialogue).toBeHidden();
    await expect(ligne.getByRole('button', { name: /^Historique/ })).toBeFocused();
  });

  test('offert aussi sur une tâche close : c’est là qu’on se demande qui l’a fait avancer', async ({
    page,
  }) => {
    await simulerLApi(page, {
      taches: { ...FILE_TACHES, elements: [{ ...TACHE_A_FAIRE, etat: 'FAITE', libelleEtat: 'Faite', transitions: [] }] },
      historiqueTache: HISTORIQUE_PARTIEL,
    });
    await page.goto('/taches');
    await expect(page.getByRole('button', { name: /^Historique — Rappeler/ })).toBeVisible();
  });

  for (const { nom, largeur, hauteur } of LARGEURS) {
    test(`historique ouvert, sans débordement ni recouvrement — ${nom}`, async ({ page }) => {
      await page.setViewportSize({ width: largeur, height: hauteur });
      await page.goto('/taches');
      await page.getByRole('button', { name: /^Historique — Rappeler/ }).click();
      await expect(page.getByRole('dialog', { name: 'Historique de la tâche' })).toBeVisible();
      const ecran = `Tâches — historique (${nom})`;
      await verifierAucunDebordement(page, ecran);
      await verifierAucunRecouvrementGeneral(page, ecran);
      await verifierLesCibles(page, ecran);
    });
  }
});

/** Devis 5.7 — l'historique relit la note de réalisation, à l'heure de l'établissement. */
const HISTORIQUE_ACHEVE = {
  complet: true,
  transitions: [
    { ...HISTORIQUE_PARTIEL.transitions[0], realisation: null },
    {
      nature: 'TRANSITION',
      intervenantAvant: null,
      intervenantApres: null,
      de: 'A_FAIRE',
      libelleDe: 'À faire',
      vers: 'FAITE',
      libelleVers: 'Faite',
      transition: 'TERMINER',
      libelleTransition: 'Terminer',
      versionDuCycle: 1,
      auteur: 'inf.tremblay',
      survenueA: '2026-08-19T15:00:00Z',
      motif: null,
      realisation: {
        constat: 'Usager joint, saturation stable à 94 %',
        dureeEnMinutes: 20,
        realiseeLe: '2026-08-19T10:30:00',
        fuseau: 'America/Toronto',
        realiseeA: '2026-08-19T14:30:00Z',
      },
    },
  ],
};

/**
 * Devis 5.7 — l'achèvement d'une tâche documente sa réalisation : saisie dans le flux de la page,
 * jamais dans un panneau qui recouvre la file; erreurs dites en clair, à côté des champs.
 */
test.describe('Réalisation documentée d’une tâche (Devis 5.7)', () => {
  const REFUS_DU_SERVEUR = 'La réalisation ne peut pas être datée dans le futur.';

  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page, { taches: FILE_TACHES, historiqueTache: HISTORIQUE_ACHEVE });
  });

  async function ouvrirLaSaisie(page: import('@playwright/test').Page) {
    await page.goto('/taches');
    const terminer = page.getByRole('button', { name: /^Terminer… — Rappeler/ });
    await expect(terminer).toHaveAttribute('aria-expanded', 'false');
    await terminer.click();
    await expect(terminer).toHaveAttribute('aria-expanded', 'true');
    const saisie = page.getByRole('region', { name: 'Documenter la réalisation' });
    await expect(saisie).toBeVisible();
    return saisie;
  }

  test('la note s’ouvre dans la page, refuse un constat vide en clair, puis part avec la transition', async ({
    page,
  }) => {
    let corps: unknown = null;
    await page.route('**/api/taches/*/transitions/TERMINER', async (route) => {
      corps = route.request().postDataJSON();
      await route.fulfill({ status: 204 });
    });
    const saisie = await ouvrirLaSaisie(page);
    await expect(page.getByRole('heading', { name: 'Documenter la réalisation' })).toBeFocused();
    await expect(saisie.getByRole('dialog')).toHaveCount(0);
    const constat = saisie.getByRole('textbox', { name: /Constat \(obligatoire\)/ });
    await expect(constat).toHaveAttribute('required', '');
    await expect(constat).toHaveAccessibleDescription(/2000 caractères/);
    await verifierLAccessibilite(page, 'Tâches — note de réalisation ouverte');

    const envoyer = saisie.getByRole('button', { name: 'Terminer et consigner' });
    await envoyer.click();
    await expect(saisie.getByRole('alert')).toHaveText(/constat est obligatoire/);
    expect(corps).toBeNull();
    await verifierLAccessibilite(page, 'Tâches — note de réalisation, refus affiché');

    await constat.fill('Usager joint, saturation stable à 94 %');
    await saisie.getByRole('spinbutton', { name: /Durée réelle en minutes/ }).fill('20');
    await saisie.getByLabel(/Réalisée le/).fill('2026-08-19T10:30');
    await envoyer.click();

    await expect(saisie).toBeHidden();
    expect(corps).toEqual({
      realisation: {
        constat: 'Usager joint, saturation stable à 94 %',
        dureeEnMinutes: 20,
        realiseeLe: '2026-08-19T10:30',
      },
    });
  });

  test('une durée hors bornes est refusée avant l’envoi, en disant quoi corriger', async ({ page }) => {
    const saisie = await ouvrirLaSaisie(page);
    await saisie.getByRole('textbox', { name: /Constat/ }).fill('Fait');
    await saisie.getByRole('spinbutton', { name: /Durée réelle en minutes/ }).fill('1441');
    await saisie.getByRole('button', { name: 'Terminer et consigner' }).click();
    await expect(saisie.getByRole('alert')).toHaveText(/de 1 à 1440/);
  });

  test('le refus du serveur s’affiche à côté de la saisie, qui reste ouverte et remplie', async ({ page }) => {
    await page.route('**/api/taches/*/transitions/TERMINER', async (route) => {
      await route.fulfill({
        status: 422,
        contentType: 'application/problem+json',
        json: { title: 'Règle métier', status: 422, detail: REFUS_DU_SERVEUR },
      });
    });
    const saisie = await ouvrirLaSaisie(page);
    const constat = saisie.getByRole('textbox', { name: /Constat/ });
    await constat.fill('Usager joint');
    await saisie.getByRole('button', { name: 'Terminer et consigner' }).click();

    await expect(saisie.getByRole('alert')).toHaveText(REFUS_DU_SERVEUR);
    await expect(constat).toHaveValue('Usager joint');
  });

  test('Annuler referme la saisie sans rien envoyer', async ({ page }) => {
    let envoye = false;
    await page.route('**/api/taches/*/transitions/TERMINER', async (route) => {
      envoye = true;
      await route.fulfill({ status: 204 });
    });
    const saisie = await ouvrirLaSaisie(page);
    await saisie.getByRole('button', { name: 'Annuler', exact: true }).click();
    await expect(saisie).toBeHidden();
    expect(envoye).toBe(false);
  });

  test('l’historique relit la note : constat, durée, heure de l’établissement et auteur', async ({ page }) => {
    await page.goto('/taches');
    await page.getByRole('button', { name: /^Historique — Rappeler/ }).click();
    const dialogue = page.getByRole('dialog', { name: 'Historique de la tâche' });
    const achevement = dialogue.getByRole('listitem').nth(1);
    await expect(achevement).toContainText('Terminer');
    await expect(achevement).toContainText('Réalisation le');
    await expect(achevement).toContainText('10 h 30');
    await expect(achevement).toContainText('durée réelle : 20 min');
    await expect(achevement).toContainText('Constat : Usager joint, saturation stable à 94 %');
    await expect(achevement).toContainText('inf.tremblay');
    await verifierLAccessibilite(page, 'Tâches — historique avec note de réalisation');
  });

  for (const { nom, largeur, hauteur } of LARGEURS) {
    test(`note de réalisation ouverte puis refus affiché, sans débordement ni recouvrement — ${nom}`, async ({
      page,
    }) => {
      await page.route('**/api/taches/*/transitions/TERMINER', async (route) => {
        await route.fulfill({
          status: 422,
          contentType: 'application/problem+json',
          json: { title: 'Règle métier', status: 422, detail: REFUS_DU_SERVEUR },
        });
      });
      await page.setViewportSize({ width: largeur, height: hauteur });
      const saisie = await ouvrirLaSaisie(page);
      const ouverte = `Tâches — note de réalisation ouverte (${nom})`;
      await verifierAucunDebordement(page, ouverte);
      await verifierAucunRecouvrementGeneral(page, ouverte);
      await verifierLesCibles(page, ouverte);

      await saisie.getByRole('textbox', { name: /Constat/ }).fill('Usager joint');
      await saisie.getByRole('button', { name: 'Terminer et consigner' }).click();
      await expect(saisie.getByRole('alert')).toHaveText(REFUS_DU_SERVEUR);
      const refus = `Tâches — note de réalisation, refus affiché (${nom})`;
      await verifierAucunDebordement(page, refus);
      await verifierAucunRecouvrementGeneral(page, refus);
      await verifierLesCibles(page, refus);
    });
  }
});

test.describe('Éditeur de questionnaires', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'pilote');

    await page.route('**/api/questionnaires/types-de-question', async (route) => {
      await route.fulfill({
        json: [
          { code: 'OUI_NON', libelle: 'Oui ou non', exigeDesChoix: false },
          { code: 'ECHELLE', libelle: 'Échelle graduée', exigeDesChoix: true },
          { code: 'TEXTE', libelle: 'Texte libre', exigeDesChoix: false },
        ],
      });
    });

    await page.route('**/api/questionnaires?**', async (route) => {
      await route.fulfill({
        json: {
          elements: [
            {
              code: 'DYSPNEE',
              titre: 'Essoufflement quotidien',
              modifiePar: 'pilote.clinique',
              modifieA: '2026-08-18T09:00:00Z',
              questions: [
                {
                  code: 'Q1',
                  libelle: 'Êtes-vous plus essoufflé qu’hier ?',
                  aide: 'Comparez à une journée habituelle pour vous.',
                  type: 'OUI_NON',
                  choix: [],
                  obligatoire: true,
                },
              ],
            },
          ],
          numeroPage: 0,
          taillePage: 25,
          total: 1,
        },
      });
    });

    await page.route('**/api/questionnaires/DYSPNEE', async (route) => {
      await route.fulfill({
        json: {
          code: 'DYSPNEE',
          titre: 'Essoufflement quotidien',
          modifiePar: 'pilote.clinique',
          modifieA: '2026-08-18T09:00:00Z',
          questions: [
            {
              code: 'Q1',
              libelle: 'Êtes-vous plus essoufflé qu’hier ?',
              aide: 'Comparez à une journée habituelle pour vous.',
              type: 'OUI_NON',
              choix: [],
              obligatoire: true,
            },
          ],
        },
      });
    });

    await page.route('**/api/questionnaires/series', async (route) => {
      await route.fulfill({
        json: [
          {
            code: 'MPOC-SYMPTOMES',
            titre: 'Suivi quotidien — maladie pulmonaire obstructive chronique',
            intention: 'Trois questions courtes cherchant le changement par rapport à l’ordinaire.',
            nombreDeQuestions: 3,
            questions: [],
          },
        ],
      });
    });

    await page.route('**/api/questionnaires/DYSPNEE/versions', async (route) => {
      await route.fulfill({
        json: [
          {
            numeroVersion: 1,
            titre: 'Essoufflement quotidien',
            entreeEnVigueur: '2026-08-18T09:05:00Z',
            nombreDeQuestions: 1,
          },
        ],
      });
    });
  });

  test('liste les brouillons et ouvre celui qu’on choisit', async ({ page }) => {
    await page.goto('/questionnaires');

    await expect(page.getByRole('heading', { name: 'Questionnaires' })).toBeVisible();
    await page.getByRole('button', { name: /Essoufflement quotidien/ }).first().click();

    await expect(page.getByRole('region', { name: 'Édition du questionnaire' })).toBeVisible();
    // La valeur est posée par liaison de propriété, non par l'attribut « value » : on interroge
    // donc le champ par son nom accessible, ce qui vérifie du même coup qu'il en a un.
    await expect(page.getByRole('textbox', { name: "Libellé présenté à l'usager" })).toHaveValue(
      'Êtes-vous plus essoufflé qu’hier ?',
    );
  });

  test('les graduations ne sont demandées que pour les types qui en exigent', async ({ page }) => {
    await page.goto('/questionnaires');
    await page.getByRole('button', { name: /Essoufflement quotidien/ }).first().click();

    // La question est de type « oui ou non » : aucun champ de choix ne doit apparaître.
    await expect(page.getByText('Une option par point-virgule')).toHaveCount(0);

    await page.getByRole('combobox', { name: 'Type', exact: true }).last().selectOption('ECHELLE');
    await expect(page.getByText('Une option par point-virgule')).toBeVisible();
  });

  test('annonce que publier ne déplace pas les réponses déjà recueillies', async ({ page }) => {
    await page.goto('/questionnaires');

    await expect(
      page.getByText(/Publier fige une version.*réponses déjà recueillies restent/s),
    ).toBeVisible();
  });

  test('propose des séries cliniques avec ce qu’elles cherchent à repérer', async ({ page }) => {
    await page.goto('/questionnaires');
    await page.getByRole('button', { name: /Essoufflement quotidien/ }).first().click();

    await page.getByText("Partir d'une série clinique").click();

    await expect(
      page.getByRole('button', { name: /Insérer 3 question\(s\)/ }),
    ).toBeVisible();
    await expect(page.getByText(/changement par rapport à l’ordinaire/)).toBeVisible();
    await expect(
      page.getByText(/point de départ, non un instrument validé/),
      'une série présentée comme validée ferait fonder des décisions sur une fausse rigueur',
    ).toBeVisible();
  });

  test('montre la question telle que l’usager la verra, une à la fois', async ({ page }) => {
    await page.goto('/questionnaires');
    await page.getByRole('button', { name: /Essoufflement quotidien/ }).first().click();

    const apercu = page.getByRole('region', { name: 'Aperçu de la question' });
    await expect(apercu).toBeVisible();
    await expect(apercu).toContainText('Question 1 sur 1');
    await expect(apercu).toContainText('Êtes-vous plus essoufflé qu’hier ?');
    await expect(apercu, "le texte d'aide accompagne la question dans l'aperçu").toContainText(
      'journée habituelle',
    );

    // Une seule question : les deux sens de navigation sont donc fermés.
    await expect(apercu.getByRole('button', { name: 'Précédent' })).toBeDisabled();
    await expect(apercu.getByRole('button', { name: 'Continuer' })).toBeDisabled();
  });

  test('affiche le code de chaque option à côté de son libellé', async ({ page }) => {
    await page.goto('/questionnaires');
    await page.getByRole('button', { name: /Essoufflement quotidien/ }).first().click();

    await page.getByRole('combobox', { name: 'Type', exact: true }).last().selectOption('ECHELLE');

    const champ = page.getByRole('textbox', { name: 'Choix' });
    await champ.fill('HABITUEL = Comme d’habitude ; UN_PEU_PLUS = Un peu plus');

    const apercu = page.getByRole('region', { name: 'Aperçu de la question' });
    await expect(apercu).toContainText('Comme d’habitude');
    await expect(apercu).toContainText('Un peu plus');
  });

  test("respecte l'accessibilité WCAG 2.1 AA, éditeur ouvert compris", async ({ page }) => {
    await page.goto('/questionnaires');
    await expect(page.getByRole('heading', { name: 'Questionnaires' })).toBeVisible();
    await verifierLAccessibilite(page, 'Questionnaires — liste');

    await page.getByRole('button', { name: /Essoufflement quotidien/ }).first().click();
    await expect(page.getByRole('region', { name: 'Édition du questionnaire' })).toBeVisible();
    await verifierLAccessibilite(page, 'Questionnaires — éditeur');
  });
});

test.describe('Rapports', () => {
  const CATALOGUE = [
    {
      code: 'adhesion',
      titre: 'Adhésion au protocole',
      description: 'Occurrences attendues et leur devenir, par protocole.',
      colonnes: [
        { nom: 'code_protocole', description: 'Protocole appliqué', type: 'texte' },
        { nom: 'attendues', description: 'Occurrences échues sur la période', type: 'entier' },
      ],
    },
  ];

  const RAPPORT = {
    code: 'adhesion',
    titre: 'Adhésion au protocole',
    description: 'Occurrences attendues et leur devenir, par protocole.',
    colonnes: ['code_protocole', 'attendues'],
    descriptionsColonnes: ['Protocole appliqué', 'Occurrences échues sur la période'],
    lignes: [['MPOC', '48']],
    debut: '2026-07-19T12:00:00Z',
    fin: '2026-08-18T12:00:00Z',
    produitA: '2026-08-18T12:00:00Z',
    vide: false,
  };

  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'pilote');
    await page.route('**/api/rapports', async (route) => route.fulfill({ json: CATALOGUE }));
    await page.route('**/api/rapports/adhesion?**', async (route) =>
      route.fulfill({ json: RAPPORT }),
    );
  });

  test('produit un rapport et affiche la période sur laquelle il porte', async ({ page }) => {
    await page.goto('/rapports');

    await page.getByRole('button', { name: /Adhésion au protocole/ }).click();

    await expect(page.getByRole('region', { name: 'Résultat du rapport' })).toBeVisible();
    await expect(page.getByText(/Du .* au .* · produit le/)).toBeVisible();
    await expect(page.getByRole('cell', { name: '48' })).toBeVisible();
  });

  test('explique ce que compte chaque colonne', async ({ page }) => {
    await page.goto('/rapports');
    await page.getByRole('button', { name: /Adhésion au protocole/ }).click();

    // Le dictionnaire est replié par défaut : un tableau doit d'abord se lire, l'explication
    // vient à la demande de qui en a besoin.
    await page.getByText('Que compte chaque colonne ?').click();
    await expect(page.getByText('Occurrences échues sur la période')).toBeVisible();
  });

  test('offre l’export CSV par un lien, non par un téléchargement fabriqué', async ({ page }) => {
    await page.goto('/rapports');
    await page.getByRole('button', { name: /Adhésion au protocole/ }).click();

    const lien = page.getByRole('link', { name: /Exporter en CSV/ });
    await expect(lien).toHaveAttribute('href', /\/api\/rapports\/adhesion\/csv\?jours=30/);
  });

  test("respecte l'accessibilité WCAG 2.1 AA", async ({ page }) => {
    await page.goto('/rapports');
    await page.getByRole('button', { name: /Adhésion au protocole/ }).click();
    await expect(page.getByRole('region', { name: 'Résultat du rapport' })).toBeVisible();

    await verifierLAccessibilite(page, 'Rapports');
  });
});
