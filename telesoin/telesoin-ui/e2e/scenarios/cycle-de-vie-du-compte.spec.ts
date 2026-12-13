import { Locator, Page, Request, expect, test } from '@playwright/test';

import DONNEES from '../donnees/cycle-de-vie-du-compte.json' with { type: 'json' };
import DEMANDE from '../donnees/demande-d-acces.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter, seDeconnecter } from '../librairie/connexion';
import {
  LARGEURS,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Critères 18.3 et 18.13, US-645 (ADR-0244) — le cycle de vie du compte de l'usager : réémission, second facteur
 * réinitialisé après vérification de l'identité, suspension, mot de passe oublié. Cas : `cycle-de-vie-du-compte.cas.md`.
 */

const CIBLE_DU_PERSONNEL = 24;
const CIBLE_DU_PUBLIC_AGE = 44;
const PORTAIL = `**/api/registre-usagers/${DONNEES.usager}/portail`;

async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
  await expect(fermer).toHaveCount(0);
}

async function verifierLEtat(page: Page, ecran: string, cible: number): Promise<void> {
  await fermerLesMessages(page);
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, cible);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

const bouton = (lieu: Page | Locator, nom: string) => lieu.getByRole('button', { name: nom, exact: true });

/** Les requêtes du compte reçues par la doublure, dans l'ordre. */
interface Recues {
  reemissions: Request[];
  reinitialisations: Request[];
  questions: number;
}

/** La fiche de l'usager, sa carte « Accès au portail » servie avec ce compte. */
async function ouvrirLaFiche(page: Page, compte: unknown): Promise<{ carte: Locator; recues: Recues }> {
  const recues: Recues = { reemissions: [], reinitialisations: [], questions: 0 };
  await seConnecter(page, 'intervenant');
  await simulerLApi(page);
  await page.route(PORTAIL, (route) => route.fulfill({ json: {
    compte, invitationDeLUsager: DONNEES.invitationConsommee, invitationsDeProches: [], prochesLies: [] } }));
  await page.route(`${PORTAIL}/invitations/reemission`, async (route) => {
    recues.reemissions.push(route.request());
    const corps = route.request().postDataJSON() as { canalDuLien: string; canalDuCode: string };
    await route.fulfill({ status: 201, json: {
      invitation: { ...DONNEES.invitationConsommee, identifiant: '16450000-0000-4000-8000-000000000002', etat: 'ACTIVE' },
      codeDeRemise: DONNEES.codeDeRemise, lienDActivation: DONNEES.lienDActivation,
      remise: { lien: corps.canalDuLien, code: corps.canalDuCode } } });
  });
  await page.route(`${PORTAIL}/compte/questions`, async (route) => {
    recues.questions++;
    await route.fulfill({ json: { enonces: DONNEES.enonces } });
  });
  await page.route(`${PORTAIL}/compte/second-facteur/reinitialisation`, async (route) => {
    recues.reinitialisations.push(route.request());
    const corps = route.request().postDataJSON() as { reponses: string[] | null };
    if (corps.reponses && corps.reponses.join('|') !== DONNEES.reponses.join('|')) {
      await route.fulfill({ status: 422, contentType: 'application/problem+json',
        json: { title: 'Règle métier', status: 422, detail: DONNEES.refusIdentite } });
      return;
    }
    await route.fulfill({ status: 204, body: '' });
  });
  await page.goto(`/usagers/${DONNEES.usager}/fiche`);
  const carte = page.getByRole('region', { name: DONNEES.textes.region });
  await expect(carte.getByRole('heading', { name: "Compte de l'usager" })).toBeVisible();
  return { carte, recues };
}

test.describe('Cycle de vie du compte de l’usager (US-645)', () => {
  test('CV-1 et CV-2 — un compte actif se réémet; le code se montre une fois', async ({ page }) => {
    test.slow();
    const { carte, recues } = await ouvrirLaFiche(page, DONNEES.compte);
    await expect(carte).toContainText(DONNEES.compte.identifiant);
    await expect(carte).toContainText('Configuré');
    await expect(bouton(carte, 'Inviter au portail')).toHaveCount(0);
    await expect(bouton(carte, 'Réinitialiser le second facteur')).toBeVisible();
    await verifierLEtat(page, 'Compte du portail — actif', CIBLE_DU_PERSONNEL);

    await bouton(carte, "Réémettre l'invitation").click();
    await expect(carte.getByRole('form', { name: DONNEES.textes.formulaireReemission })).toBeVisible();
    await verifierLEtat(page, 'Compte du portail — réémission à remettre', CIBLE_DU_PERSONNEL);
    await bouton(carte, 'Réémettre').click();
    await expect(carte.locator('[data-code]')).toHaveText(DONNEES.textes.code);
    await expect(carte.getByRole('status').first()).toHaveText(DONNEES.textes.emise);
    expect(recues.reemissions).toHaveLength(1);
    expect(recues.reemissions[0].postDataJSON()).toEqual({ canalDuLien: 'EN_PERSONNE', canalDuCode: 'EN_PERSONNE',
      langue: 'fr-CA' });
    await verifierLEtat(page, 'Compte du portail — invitation réémise', CIBLE_DU_PERSONNEL);
  });

  test('CV-3 — en personne, la pièce attestée est exigée avant la réinitialisation', async ({ page }) => {
    test.slow();
    const { carte, recues } = await ouvrirLaFiche(page, DONNEES.compte);
    await bouton(carte, 'Réinitialiser le second facteur').click();
    const formulaire = carte.getByRole('form', { name: DONNEES.textes.formulaireReinitialisation });
    await expect(formulaire.getByRole('radio', { name: 'En personne' })).toBeChecked();
    await bouton(formulaire, 'Réinitialiser').click();
    await expect(formulaire.getByRole('alert')).toHaveText(DONNEES.textes.pieceNonAttestee);
    expect(recues.reinitialisations).toEqual([]);
    await verifierLEtat(page, 'Second facteur — attestation manquante', CIBLE_DU_PERSONNEL);

    await formulaire.getByRole('checkbox').check();
    await bouton(formulaire, 'Réinitialiser').click();
    await expect(carte.getByRole('status').first()).toHaveText(DONNEES.textes.reinitialise);
    expect(recues.reinitialisations[0].postDataJSON()).toEqual({ verification: 'EN_PERSONNE', pieceVerifiee: true,
      reponses: null });
    await verifierLEtat(page, 'Second facteur — réinitialisé', CIBLE_DU_PERSONNEL);
  });

  test('CV-4 — par les questions : les énoncés lus, une réponse fausse refusée, puis la bonne admise', async ({ page }) => {
    test.slow();
    const { carte, recues } = await ouvrirLaFiche(page, DONNEES.compte);
    await bouton(carte, 'Réinitialiser le second facteur').click();
    const formulaire = carte.getByRole('form', { name: DONNEES.textes.formulaireReinitialisation });
    await formulaire.getByRole('radio', { name: 'Par les questions de récupération' }).check();
    for (const enonce of DONNEES.enonces) {
      await expect(formulaire.getByLabel(enonce)).toBeVisible();
    }
    expect(recues.questions).toBe(1);
    await verifierLEtat(page, 'Second facteur — questions à poser', CIBLE_DU_PERSONNEL);

    await formulaire.getByLabel(DONNEES.enonces[0]).fill(DONNEES.reponses[0]);
    await formulaire.getByLabel(DONNEES.enonces[1]).fill('Québec');
    await bouton(formulaire, 'Réinitialiser').click();
    await expect(page.getByText(DONNEES.refusIdentite).first()).toBeVisible();
    await expect(formulaire).toBeVisible();

    await formulaire.getByLabel(DONNEES.enonces[1]).fill(` ${DONNEES.reponses[1]} `);
    await bouton(formulaire, 'Réinitialiser').click();
    await expect(carte.getByRole('status').first()).toHaveText(DONNEES.textes.reinitialise);
    expect(recues.reinitialisations.at(-1)!.postDataJSON()).toEqual({ verification: 'QUESTIONS_VERIFIEES',
      pieceVerifiee: false, reponses: DONNEES.reponses });
  });

  test('CV-5 — un compte suspendu au décès dit sa suspension et n’offre aucun geste', async ({ page }) => {
    const { carte } = await ouvrirLaFiche(page, { ...DONNEES.compte, actif: false,
      suspension: DONNEES.suspensionAuDeces });
    await expect(carte).toContainText('Suspendu');
    await expect(carte).toContainText(DONNEES.textes.suspenduAuDeces);
    await expect(carte).toContainText(DONNEES.textes.aideDeces);
    await expect(bouton(carte, "Réémettre l'invitation")).toHaveCount(0);
    await expect(bouton(carte, 'Réinitialiser le second facteur')).toHaveCount(0);
    await expect(bouton(carte, 'Inviter au portail')).toHaveCount(0);
    await verifierLEtat(page, 'Compte du portail — suspendu au décès', CIBLE_DU_PERSONNEL);
  });

  test('CV-6 — « Mot de passe oublié? » mène à la même demande, avec la même réponse neutre', async ({ page }) => {
    test.slow();
    const recus: Request[] = [];
    await seDeconnecter(page);
    await simulerLApi(page);
    await page.route('**/api/demandes-d-acces/etablissements', (route) => route.fulfill({ json: DEMANDE.etablissements }));
    await page.route('**/api/demandes-d-acces/defi', (route) => route.fulfill({ json: DEMANDE.defi }));
    await page.route('**/api/demandes-d-acces', async (route) => {
      recus.push(route.request());
      await route.fulfill({ status: 202, json: DEMANDE.recue });
    });
    await page.goto('/connexion');
    await page.getByRole('link', { name: DONNEES.oubli.lien }).click();
    await expect(page).toHaveURL(/\/mot-de-passe-oublie$/);
    await expect(page.getByRole('heading', { level: 1, name: DONNEES.oubli.titre })).toBeVisible();
    await expect(page.getByText(DONNEES.oubli.introduction)).toBeVisible();
    await verifierLEtat(page, 'Mot de passe oublié — formulaire', CIBLE_DU_PUBLIC_AGE);

    await page.getByLabel('Établissement qui vous suit').selectOption(DEMANDE.saisie.etablissement);
    await page.getByLabel('Prénom').fill(DEMANDE.saisie.prenom);
    await page.getByLabel('Nom de famille').fill(DEMANDE.saisie.nom);
    await page.getByLabel('Date de naissance').fill(DEMANDE.saisie.dateDeNaissance);
    await page.getByLabel('Adresse courriel').fill(DEMANDE.saisie.courriel);
    await page.getByRole('checkbox').check();
    await page.getByRole('button', { name: 'Envoyer ma demande' }).click();
    await expect(page.getByRole('heading', { level: 1, name: DONNEES.oubli.recueTitre })).toBeVisible();
    await expect(page.getByRole('status').filter({ hasText: DONNEES.oubli.recue })).toBeVisible();
    expect(recus).toHaveLength(1);
    expect(recus[0].postDataJSON()).toEqual(expect.objectContaining({ ...DEMANDE.saisie, accord: true }));
    await verifierLEtat(page, 'Mot de passe oublié — demande reçue', CIBLE_DU_PUBLIC_AGE);

    await page.goto('/mot-de-passe-oublie');
    await page.getByRole('button', { name: 'English', exact: true }).click();
    await expect(page.getByRole('heading', { level: 1, name: DONNEES.oubli.titreAnglais })).toBeVisible();
    await verifierLEtat(page, 'Mot de passe oublié — en anglais', CIBLE_DU_PUBLIC_AGE);
  });
});
