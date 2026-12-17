import { BrowserContext, Locator, Page, expect, test } from '@playwright/test';

import COMPTES from './donnees/comptes-ovh.json' with { type: 'json' };
import DONNEES from './donnees/second-facteur-ovh.json' with { type: 'json' };
import { casOvh, seConnecter } from './librairie/ovh';
import { codeFrais } from './librairie/totp';
import { verifierLAccessibilite } from '../librairie/accessibilite';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesChampsAlignes,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Second facteur de l'application web sur un vrai serveur (`second-facteur-ovh.cas.md`; Devis 18.4, 18.5) : un compte
 * du personnel l'active, se connecte en deux temps, se dépanne par un code de secours, rédige ses questions de
 * récupération; l'administration vérifie son identité et désarme le facteur. Les cas se suivent et partagent la clé,
 * qui naît à l'écran et ne vit qu'en mémoire. Le compte revient à son état de départ à la fin, même en cas d'échec.
 */

const COMPTE = COMPTES.comptes[DONNEES.compte as keyof typeof COMPTES.comptes].identifiant;
const VIDEO = { width: 1280, height: 800 };

let cle = '';
let codesDeSecours: string[] = [];
/** La session que le code de secours a ouverte au cas 3 : le cas 4 la reprend, sans consommer de tentative. */
let sessionParLeSecours: Parameters<BrowserContext['addCookies']>[0] = [];

/** Chaque état, à chaque largeur : SGQRI 008 3.0 / WCAG 2.2 AA, aucun débordement ni recouvrement, cibles, champs alignés. */
async function controler(page: Page, ecran: string): Promise<void> {
  for (const largeur of DONNEES.largeurs) {
    await page.setViewportSize({ width: largeur, height: 900 });
    const nom = `${ecran} (${largeur} px)`;
    await verifierAucunDebordement(page, nom);
    await verifierAucunRecouvrementGeneral(page, nom);
    await verifierAucunTexteRecouvert(page, nom);
    await verifierLesCibles(page, nom);
    await verifierLesChampsAlignes(page, nom);
    await verifierLAccessibilite(page, nom);
  }
  await page.setViewportSize(VIDEO);
}

const facteur = (page: Page): Locator => page.getByRole('region', { name: /Second facteur/ });
const questions = (page: Page): Locator => page.getByRole('region', { name: 'Questions de récupération' });
const champDuCode = (page: Page): Locator => page.getByLabel('Code à six chiffres');
const continuer = (page: Page): Locator => page.locator('form button[type="submit"]');

async function ouvrirMonCompte(page: Page): Promise<void> {
  await page.goto('/mon-compte', { waitUntil: 'domcontentloaded' });
  await expect(page.getByRole('heading', { level: 1, name: 'Mon compte' })).toBeVisible();
}

async function motDePasse(page: Page): Promise<void> {
  await page.context().clearCookies();
  await page.goto('/connexion', { waitUntil: 'domcontentloaded' });
  await page.getByLabel('Identifiant').fill(COMPTE);
  await page.locator('input[type="password"]').fill(COMPTES.motDePasse);
  await page.getByRole('button', { name: 'Se connecter', exact: true }).click();
  await expect(champDuCode(page)).toBeVisible();
}

async function reprendre(page: Page, temoins: Parameters<BrowserContext['addCookies']>[0]): Promise<void> {
  expect(temoins.length, 'une session ouverte au cas 3').toBeGreaterThan(0);
  await page.context().clearCookies();
  await page.context().addCookies(temoins);
  // L'identité se garde par onglet : un premier écran la reprend du serveur.
  await page.goto('/connexion', { waitUntil: 'networkidle' });
  await page.goto('/accueil', { waitUntil: 'domcontentloaded' });
  await connecte(page);
}

async function connecte(page: Page): Promise<void> {
  await expect(page).not.toHaveURL(/\/connexion/);
  const session = await (await page.request.get('/api/session')).json() as { identifiant?: string };
  expect(session.identifiant).toBe(COMPTE);
}

/** Remet le compte sans second facteur : l'administration le désarme si l'exécution s'est arrêtée en chemin. */
async function remettreSansFacteur(page: Page): Promise<void> {
  await seConnecter(page, 'administration');
  await page.request.get('/api/session');
  const jeton = (await page.context().cookies()).find((temoin) => temoin.name === 'XSRF-TOKEN')?.value ?? '';
  const reponse = await page.request.delete(`/api/second-facteur/comptes/${COMPTE}`, { headers: { 'X-XSRF-TOKEN': jeton } });
  if (reponse.status() < 300) return;
  // Le serveur refuse de désarmer ce qui n'existe pas : c'est l'état voulu. Tout autre refus fait échouer la suite.
  expect(reponse.status(), await reponse.text()).toBe(403);
  expect((await reponse.json() as { detail?: string }).detail).toMatch(/Aucun second facteur/);
}

test.describe.configure({ mode: 'serial' });

test.describe('Second facteur de l’application web, sur un vrai serveur', () => {
  test.beforeAll(async ({ browser }) => {
    const page = await browser.newPage();
    await remettreSansFacteur(page);
    await page.close();
  });

  test.afterAll(async ({ browser }) => {
    const page = await browser.newPage();
    await remettreSansFacteur(page);
    await page.close();
  });

  casOvh(DONNEES, 'OVH-MFA-1', async ({ page, dire }) => {
    await page.goto('/connexion', { waitUntil: 'domcontentloaded' });
    await page.getByLabel('Identifiant').fill(COMPTE);
    await page.locator('input[type="password"]').fill(COMPTES.motDePasse);
    await page.getByRole('button', { name: 'Se connecter', exact: true }).click();
    await connecte(page);
    await dire('compte');
    await ouvrirMonCompte(page);
    await expect(facteur(page)).toContainText('ne demande aucun réseau');
    await controler(page, 'Mon compte — second facteur à activer');

    await dire('activer');
    await facteur(page).getByRole('button', { name: 'Activer le second facteur' }).click();
    await expect(facteur(page).locator('img.code-qr')).toBeVisible();
    await expect(facteur(page)).toContainText('Microsoft Authenticator');
    cle = (await facteur(page).getByLabel('Clé à recopier').innerText()).replace(/\s+/g, '');
    expect(cle).toMatch(/^[A-Z2-7]{16,}$/);
    await controler(page, 'Mon compte — code QR et clé affichés');

    await dire('refus');
    await facteur(page).getByLabel(/Code affiché/).fill(DONNEES.codeFaux);
    await facteur(page).getByRole('button', { name: 'Confirmer' }).click();
    await expect(facteur(page).getByRole('alert')).toBeVisible();
    await controler(page, 'Mon compte — code faux refusé');

    await dire('confirmer');
    await facteur(page).getByLabel(/Code affiché/).fill(await codeFrais(page, COMPTE, cle));
    await facteur(page).getByRole('button', { name: 'Confirmer' }).click();
    const codes = facteur(page).locator('ul.codes li');
    await expect(codes.first()).toBeVisible();
    codesDeSecours = await codes.allInnerTexts();
    expect(codesDeSecours.length).toBeGreaterThanOrEqual(8);
    await controler(page, 'Mon compte — codes de secours remis');

    await dire('noter');
    await facteur(page).getByRole('button', { name: 'Je les ai notés' }).click();
    await expect(facteur(page).locator('ul.codes')).toHaveCount(0);
    await expect(facteur(page).getByRole('status').filter({ hasText: /est actif/ })).toBeVisible();
    expect((await (await page.request.get('/api/second-facteur')).json()).actif).toBe(true);
  });

  casOvh(DONNEES, 'OVH-MFA-2', async ({ page, dire }) => {
    await dire('motDePasse');
    await motDePasse(page);
    await expect(page.locator('input[type="password"]'), 'le code remplace le mot de passe').toHaveCount(0);
    expect((await page.request.get('/api/accueil')).status(), 'sans code, aucune donnée').not.toBe(200);
    await controler(page, 'Connexion — code demandé');

    await dire('refus');
    await champDuCode(page).fill(DONNEES.codeFaux);
    await continuer(page).click();
    await expect(page.getByRole('alert').filter({ hasText: /Ce code ne correspond pas/ })).toBeVisible();
    await controler(page, 'Connexion — code faux refusé');

    await dire('entrer');
    await champDuCode(page).fill(await codeFrais(page, COMPTE, cle));
    await continuer(page).click();
    await connecte(page);
  });

  casOvh(DONNEES, 'OVH-MFA-3', async ({ page, dire }) => {
    const [code] = codesDeSecours;
    expect(code, 'un code de secours remis au cas 1').toBeTruthy();
    await dire('motDePasse');
    await motDePasse(page);
    await dire('secours');
    await page.getByRole('button', { name: /code de secours/ }).click();
    await expect(page.getByLabel('Code de secours')).toBeVisible();
    await controler(page, 'Connexion — code de secours demandé');

    await dire('entrer');
    await page.getByLabel('Code de secours').fill(code!);
    await continuer(page).click();
    await connecte(page);
    sessionParLeSecours = await page.context().cookies();

    await dire('rejeu');
    await motDePasse(page);
    await page.getByRole('button', { name: /code de secours/ }).click();
    await page.getByLabel('Code de secours').fill(code!);
    await continuer(page).click();
    await expect(page.getByRole('alert')).toBeVisible();
    await expect(page).toHaveURL(/\/connexion/);

    // Le frein compte chaque étape (Devis 18.14, 10 par identifiant et par quart d'heure) : la session ouverte par le
    // code de secours est reprise plutôt que rouverte par le téléphone.
    await dire('restants');
    await reprendre(page, sessionParLeSecours);
    await ouvrirMonCompte(page);
    await expect(facteur(page).getByRole('status')).toContainText(`${codesDeSecours.length - 1} code(s) de secours restant(s)`);
  });

  casOvh(DONNEES, 'OVH-MFA-4', async ({ page, dire }) => {
    // Chaque cas part d'un navigateur neuf : il reprend la session du cas 3, toujours ouverte.
    await reprendre(page, sessionParLeSecours);
    await ouvrirMonCompte(page);
    await dire('expliquer');
    await expect(questions(page)).toContainText("n'ouvrent aucune session");
    await dire('ecrire');
    for (const [rang, [enonce, reponse]] of DONNEES.questions.entries()) {
      await questions(page).locator(`#enonce-${rang}`).fill(enonce!);
      await questions(page).locator(`#reponse-${rang}`).fill(reponse!);
    }
    await controler(page, 'Mon compte — questions de récupération saisies');
    await dire('enregistrer');
    await questions(page).getByRole('button', { name: 'Enregistrer mes questions' }).click();
    // Deux avis possibles : la confirmation de l'envoi, et le décompte quand des questions existaient déjà.
    await expect(questions(page).getByRole('status').filter({ hasText: 'Vos questions sont enregistrées.' })).toBeVisible();
    await expect(questions(page).getByRole('status').filter({ hasText: /^\s*3 questions sont enregistrées/ })).toBeVisible();
    await controler(page, 'Mon compte — questions de récupération enregistrées');
    const etat = await (await page.request.get('/api/questions-de-recuperation')).json() as Record<string, unknown>;
    expect(JSON.stringify(etat), 'les réponses ne reviennent jamais du serveur').not.toContain(DONNEES.questions[0]![1]);
  });

  casOvh(DONNEES, 'OVH-MFA-5', async ({ page, dire }) => {
    await page.context().clearCookies();
    await seConnecter(page, 'administration');
    await page.goto('/administration', { waitUntil: 'domcontentloaded' });
    await expect(page.getByRole('heading', { level: 1, name: "Comptes de l'établissement" })).toBeVisible();
    await dire('trouver');
    const verifier = page.getByRole('button', { name: new RegExp(`^Vérifier l'identité… — ${COMPTE.replace('.', '\\.')}`) });
    await expect(verifier).toBeVisible();

    await dire('mauvaises');
    await verifier.click();
    const dialogue = page.getByRole('dialog', { name: "Vérifier l'identité" });
    for (const [rang, reponse] of DONNEES.mauvaisesReponses.entries()) await dialogue.locator(`#reponse-${rang}`).fill(reponse);
    await dialogue.getByRole('button', { name: 'Vérifier les réponses' }).click();
    await expect(dialogue.getByRole('status')).toContainText('ne concordent pas');
    await controler(page, "Administration — vérification de l'identité refusée");

    await dire('bonnes');
    for (const [rang, [, reponse]] of DONNEES.questions.entries()) await dialogue.locator(`#reponse-${rang}`).fill(reponse!);
    await dialogue.getByRole('button', { name: 'Vérifier les réponses' }).click();
    await expect(dialogue.getByRole('status')).toContainText(/concordent/);
    await expect(dialogue.getByRole('status')).not.toContainText('ne concordent pas');
    await controler(page, "Administration — identité vérifiée");

    await dire('desarmer');
    await page.keyboard.press('Escape');
    const desarme = page.waitForResponse((r) => r.url().includes(`/api/second-facteur/comptes/${COMPTE}`) && r.request().method() === 'DELETE');
    await page.getByRole('button', { name: new RegExp(`^Désarmer le second facteur — ${COMPTE.replace('.', '\\.')}`) }).click();
    expect((await desarme).ok(), 'le serveur a désarmé le facteur').toBe(true);

    await dire('sansCode');
    await page.context().clearCookies();
    await page.goto('/connexion', { waitUntil: 'domcontentloaded' });
    await page.getByLabel('Identifiant').fill(COMPTE);
    await page.locator('input[type="password"]').fill(COMPTES.motDePasse);
    await page.getByRole('button', { name: 'Se connecter', exact: true }).click();
    await connecte(page);
  });
});
