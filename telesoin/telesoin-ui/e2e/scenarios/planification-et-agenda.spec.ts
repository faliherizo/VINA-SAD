import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import {
  CONSIGNE_A_DEUX,
  EQUIPE_DE_PLANIFICATION,
  SANS_HORAIRE,
  USAGER_A_DEUX,
} from '../librairie/planification-simulee';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Lot E2 — critères 5.2, 5.3 et 5.8 du Devis (ADR-0040) : l'agenda unifié de l'intervenante et celui
 * d'une équipe, tous modes dans un même fil; planifier une intervention récurrente; assigner, voir un
 * avertissement attendre son motif puis être accepté, et un conflit bloquant; déplacer, annuler;
 * reconnaître une compétence. Lot E7 (critère 3.5, ADR-0055) : chez un usager dont la consigne exige deux
 * intervenants, l'assignation d'un seul est bloquée et la consigne dite; à deux, elle passe; la catégorie se
 * règle à l'écran Référentiels par sa case « exigeDeuxIntervenants ».
 *
 * <p>Chaque état (agenda, planification ouverte, assignation ouverte, avertissement affiché, blocage
 * affiché, déplacement et annulation ouverts, compétences) est éprouvé : axe-core sans violation (SGQRI
 * 008 3.0 / WCAG 2.2 AA), aucun débordement ni recouvrement, cibles d'au moins 44 px, aux quatre largeurs.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

async function ouvrir(page: Page, compte: NomDeCompte): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.goto('/agenda');
}

/*
 * Depuis US-575 (maquette E09), l'agenda est une grille de blocs; les gestes sur une occurrence — assigner, déplacer,
 * annuler — se font dans le panneau de l'occurrence choisie, inséré dans le flux.
 */
const panneau = (page: Page) => page.locator('ts-occurrence-choisie');
const gestes = (page: Page) => panneau(page).getByRole('group', { name: 'Gestes sur l’occurrence' });
const assignation = (page: Page) => panneau(page).getByRole('form', { name: 'Assigner des intervenants' });

/** Les messages de la coquille sont éprouvés par leurs propres scénarios : on les ferme avant de mesurer. */
async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
  await expect(fermer).toHaveCount(0);
}

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await fermerLesMessages(page);
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, 44);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

test.describe('Agenda de l’intervenante (critère 5.8)', () => {
  test('sa semaine, une liste par jour, chaque intervention avec son mode écrit', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'intervenant');
    const mardi = page.getByRole('list', { name: 'Interventions, Mardi 24 novembre 2026' });
    await expect(mardi.getByRole('listitem')).toHaveCount(1);
    const visite = mardi.getByRole('button');
    await expect(visite).toHaveAccessibleName(/09:00 à 09:45/);
    await expect(visite).toContainText('Visite à domicile');
    await expect(visite).toContainText('Boucher, Sophie');
    await expect(page.getByRole('button', { name: 'Planifier une intervention' })).toHaveCount(0);
    await verifierLEtat(page, 'Agenda — intervenante, semaine');

    await page.getByRole('button', { name: 'Jour', exact: true }).click();
    await page.getByRole('button', { name: 'Suivant' }).click();
    await expect(page.getByRole('heading', { name: 'Mardi 24 novembre 2026' })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Lundi 23 novembre 2026' })).toHaveCount(0);
    await mardi.getByRole('button').click();
    await expect(panneau(page)).toContainText('Prévue');
  });
});

test.describe('Planification et assignation (critères 5.2 et 5.3)', () => {
  test('planifie une série, assigne malgré un avertissement motivé, voit un blocage, déplace et annule',
    async ({ page }) => {
      test.slow();
      await ouvrir(page, 'pilote');
      await page.getByLabel('Agenda de').selectOption('equipe');
      await page.getByRole('combobox', { name: 'Équipe', exact: true }).selectOption(EQUIPE_DE_PLANIFICATION);
      const mardi = page.getByRole('list', { name: 'Interventions, Mardi 24 novembre 2026' });
      await expect(mardi.getByRole('listitem')).toHaveCount(2);
      await expect(mardi).toContainText('Rencontre interprofessionnelle');
      await expect(mardi).toContainText('Non assignée');
      await verifierLEtat(page, 'Agenda — équipe');

      await page.getByRole('button', { name: 'Planifier une intervention' }).click();
      await verifierLEtat(page, 'Agenda — planification ouverte');
      const planification = page.getByRole('form', { name: 'Planifier une intervention' });
      await page.getByLabel('Équipe responsable').selectOption(EQUIPE_DE_PLANIFICATION);
      await page.getByLabel('Mode', { exact: true }).selectOption({ label: 'Téléconsultation' });
      await page.getByLabel('Service', { exact: true }).selectOption({ label: 'Soins infirmiers' });
      await page.getByLabel('Priorité', { exact: true }).selectOption({ label: 'Urgente' });
      await page.getByLabel('Lieu').fill('En ligne');
      await page.getByLabel('Premier jour').fill('2026-11-25');
      await page.getByLabel('Se répète').selectOption('HEBDOMADAIRE');
      await page.getByLabel('Nombre d\'occurrences').fill('2');
      await page.getByRole('checkbox', { name: 'Mercredi' }).check();
      await verifierLEtat(page, 'Agenda — récurrence hebdomadaire');
      await planification.getByRole('button', { name: 'Planifier', exact: true }).click();
      const mercredi = page.getByRole('list', { name: 'Interventions, Mercredi 25 novembre 2026' });
      await expect(mercredi).toContainText('Téléconsultation');

      await mardi.getByRole('button').filter({ hasText: 'Rencontre interprofessionnelle' }).click();
      await gestes(page).getByRole('button', { name: 'Assigner' }).click();
      await verifierLEtat(page, 'Agenda — assignation ouverte');
      await assignation(page).getByRole('checkbox', { name: SANS_HORAIRE }).check();
      await assignation(page).getByRole('button', { name: 'Assigner', exact: true }).click();
      await expect(assignation(page).getByRole('alert')).toContainText('Assignation bloquée');
      await expect(assignation(page).getByRole('alert')).toContainText('Compétence ou qualification manquante');
      await verifierLEtat(page, 'Agenda — conflit bloquant affiché');

      await mardi.getByRole('button').filter({ hasText: 'Visite à domicile' }).click();
      await gestes(page).getByRole('button', { name: 'Assigner' }).click();
      await assignation(page).getByRole('checkbox', { name: SANS_HORAIRE }).check();
      await assignation(page).getByRole('button', { name: 'Assigner', exact: true }).click();
      await expect(assignation(page).getByRole('alert')).toContainText('Avertissements : acceptez-les en donnant un motif.');
      await expect(assignation(page).getByRole('alert')).toContainText('Hors de sa disponibilité');
      await verifierLEtat(page, 'Agenda — avertissement affiché');
      await assignation(page).getByLabel('Motif d\'acceptation').fill('Remplacement de dernière minute');
      await assignation(page).getByRole('button', { name: 'Accepter et assigner' }).click();
      await expect(panneau(page)).toContainText(`inf.tremblay, ${SANS_HORAIRE}`);
      await expect(panneau(page)).toContainText('motif : Remplacement de dernière minute');

      await gestes(page).getByRole('button', { name: 'Déplacer' }).click();
      await verifierLEtat(page, 'Agenda — déplacement ouvert');
      const deplacement = panneau(page).getByRole('form', { name: 'Déplacer l\'occurrence' });
      await deplacement.getByLabel('Nouveau début').fill('2026-11-24T10:30');
      await deplacement.getByRole('button', { name: 'Déplacer', exact: true }).click();
      const visite = mardi.getByRole('button').filter({ hasText: 'Visite à domicile' });
      await expect(visite).toHaveAccessibleName(/10:30 à 11:15/);
      await expect(visite).toContainText('Déplacée');
      // ADR-0184 : le déplacement consigné se relit au panneau — qui, quand, d'où vers où.
      const historique = panneau(page).getByRole('region', { name: 'Déplacements' });
      await expect(historique).toContainText(/l’a déplacée du 2026-11-24 \d{2}:\d{2}–\d{2}:\d{2} au 2026-11-24 10:30–11:15\./);
      await verifierLEtat(page, 'Agenda — déplacements consignés');

      await gestes(page).getByRole('button', { name: 'Annuler' }).click();
      await verifierLEtat(page, 'Agenda — annulation ouverte');
      const annulation = panneau(page).getByRole('form', { name: 'Annuler l\'occurrence' });
      await annulation.getByLabel('Motif de l\'annulation').fill('Usagère hospitalisée');
      await annulation.getByRole('button', { name: 'Annuler l\'occurrence' }).click();
      await expect(mardi).toContainText('Annulée : Usagère hospitalisée');
    });

  test('reconnaît une compétence à un intervenant, puis la retire', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote');
    await page.getByLabel('Agenda de').selectOption('intervenant');
    await page.getByRole('combobox', { name: 'Intervenant' }).selectOption(SANS_HORAIRE);
    await expect(page.getByRole('heading', { name: `Compétences reconnues à ${SANS_HORAIRE}` })).toBeVisible();
    await page.getByLabel('Compétence', { exact: true }).selectOption({ label: 'Permis de conduire valide' });
    await page.getByRole('button', { name: 'Reconnaître' }).click();
    const liste = page.getByRole('list', { name: 'Compétences reconnues' });
    await expect(liste).toContainText('Permis de conduire valide');
    await verifierLEtat(page, 'Agenda — compétences d’un intervenant');
    await page.getByRole('button', { name: 'Retirer Permis de conduire valide' }).click();
    await expect(liste).toContainText('Aucune compétence reconnue.');
  });
});

test.describe('Consigne qui exige deux intervenants (critère 3.5)', () => {
  test('seule chez l’usager, l’assignation est bloquée et la consigne dite; à deux, elle passe', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote');
    await page.getByLabel('Agenda de').selectOption('equipe');
    await page.getByRole('combobox', { name: 'Équipe', exact: true }).selectOption(EQUIPE_DE_PLANIFICATION);
    const jeudi = page.getByRole('list', { name: 'Interventions, Jeudi 26 novembre 2026' });
    const visite = jeudi.getByRole('button').filter({ hasText: USAGER_A_DEUX.nom });
    await expect(visite).toContainText('Consigne de sécurité');
    await visite.click();
    await expect(panneau(page)).toContainText(CONSIGNE_A_DEUX.categorie);
    await gestes(page).getByRole('button', { name: 'Assigner' }).click();
    await assignation(page).getByRole('checkbox', { name: 'inf.tremblay' }).check();
    await assignation(page).getByRole('button', { name: 'Assigner', exact: true }).click();
    const refus = assignation(page).getByRole('alert');
    await expect(refus).toContainText('Assignation bloquée');
    await expect(refus).toContainText('Une consigne de sécurité exige deux intervenants');
    await expect(refus).toContainText(`${CONSIGNE_A_DEUX.categorie} : ${CONSIGNE_A_DEUX.texte}`);
    await verifierLEtat(page, 'Agenda — consigne à deux, assignation d’un seul bloquée');

    await assignation(page).getByRole('checkbox', { name: 'pilote.clinique' }).check();
    await assignation(page).getByRole('button', { name: 'Assigner', exact: true }).click();
    await expect(panneau(page)).toContainText('inf.tremblay, pilote.clinique');
    await verifierLEtat(page, 'Agenda — consigne à deux, assignée à deux');
  });

  test('la catégorie « Intervention à deux » porte sa case « Exige deux intervenants » aux référentiels',
    async ({ page }) => {
      test.slow();
      await seConnecter(page, 'administration');
      await simulerLApi(page);
      await page.goto('/referentiels');
      await page.getByRole('button', { name: /Catégories de consigne de sécurité/ }).click();
      await verifierLEtat(page, 'Référentiels — catégorie de consigne de sécurité');
      await page.getByRole('button', { name: 'Modifier — Intervention à deux' }).click();
      await expect(page.getByRole('checkbox', { name: 'Exige deux intervenants' })).toBeChecked();
      await expect(page.getByText('exigeDeuxIntervenants')).toHaveCount(0);
      await verifierLEtat(page, 'Référentiels — catégorie de consigne à deux');
    });
});
