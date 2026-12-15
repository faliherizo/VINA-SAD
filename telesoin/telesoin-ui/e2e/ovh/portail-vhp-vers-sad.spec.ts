import { execFileSync } from 'node:child_process';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';

import { Page, expect, test } from '@playwright/test';

import DONNEES from './donnees/portail-vhp-vers-sad.json' with { type: 'json' };
import { codeFrais } from './librairie/totp';
import { verifierLAccessibilite } from '../librairie/accessibilite';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Du portail VHP au module SAD, sur le vrai déploiement OVH (US-639, ADR-0241 et ADR-0271;
 * `portail-vhp-vers-sad.cas.md`). Aucun secret dans le dépôt : sans l'environnement, la suite est ignorée.
 */
const MOT_DE_PASSE = process.env['OVH_VHP_MOT_DE_PASSE'] ?? '';
const GRAINE = process.env['OVH_VHP_GRAINE_TOTP'] ?? '';
const HOTE = process.env['OVH_VHP_HOTE'] ?? '';
const { compte, portail, fournisseur } = DONNEES;

async function controler(page: Page, ecran: string): Promise<void> {
  for (const largeur of DONNEES.largeurs) {
    await page.setViewportSize({ width: largeur, height: 900 });
    const nom = `${ecran} (${largeur} px)`;
    await verifierAucunDebordement(page, nom);
    await verifierAucunRecouvrementGeneral(page, nom);
    await verifierLesCibles(page, nom, 44);
    await verifierLAccessibilite(page, nom);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

async function ouvrirLePortail(page: Page): Promise<void> {
  await page.goto(`${portail}/bff/connexion/demarrer/vhp`);
  await expect(page).toHaveURL(new RegExp(`^${fournisseur}/realms/vhp/`));
  await page.locator('#username').fill(compte.identifiant);
  await page.locator('#password').fill(MOT_DE_PASSE);
  await page.locator('#kc-login').click();
  await page.locator('#otp').fill(await codeFrais(page, `vhp/${compte.identifiant}`, GRAINE));
  await page.locator('#kc-login').click();
  await page.waitForURL((adresse) => adresse.origin === portail, { waitUntil: 'commit' });
}

async function codesDesModules(page: Page): Promise<string> {
  const reponse = await page.request.get(`${portail}/bff/api/v1/moi/modules`);
  expect(reponse.status()).toBe(200);
  return reponse.text();
}

async function seConnecterATelesoinParVhp(page: Page): Promise<void> {
  await page.goto('/connexion');
  await page.getByRole('button', { name: DONNEES.bouton }).click();
}

/** L'état du module, par la console de VHP; lancé sur l'hôte, seul à lire ses secrets. */
function module(etat: 'actif' | 'inactif'): void {
  const script = join(process.cwd(), '..', 'deploiement', 'ovh', 'vhp', 'keycloak', 'module-d-un-locataire.py');
  execFileSync('ssh', ['-o', 'BatchMode=yes', HOTE,
    `python3 - ${DONNEES.domaineDesTenants} ${DONNEES.tenant} ${DONNEES.module.code} ${etat}`],
  { input: readFileSync(script), timeout: 120_000 });
}

test.describe('Du portail VHP au module SAD — OVH (US-639)', () => {
  test.skip(!MOT_DE_PASSE || !GRAINE, 'OVH_VHP_MOT_DE_PASSE et OVH_VHP_GRAINE_TOTP requis (cas .md).');
  test.describe.configure({ timeout: 600_000 });

  test('PV-01 — portail, module SAD offert, puis Télésoin sans nouvelle saisie', async ({ page }) => {
    await ouvrirLePortail(page);
    expect(await codesDesModules(page)).toContain(`"${DONNEES.module.code}"`);

    await page.goto(`${portail}${DONNEES.module.chemin}`);
    await expect(page, 'la tuile mène à Télésoin').toHaveURL(/^https:\/\/telesoin\.vinaitsolution\.com\//);

    const pagesDuFournisseur: string[] = [];
    page.on('domcontentloaded', (vue) => {
      if (vue.url().startsWith(fournisseur)) pagesDuFournisseur.push(new URL(vue.url()).pathname);
    });
    await seConnecterATelesoinParVhp(page);
    await expect(page).toHaveURL(/\/(accueil|tableau-bord)/, { timeout: 30_000 });
    expect(pagesDuFournisseur, 'aucune page de saisie du fournisseur').toEqual([]);

    const session = await (await page.request.get('/api/session')).json();
    expect(session.identifiant).toBe(compte.identifiant);
    expect(session.nomAffichage).toBe(compte.nomAffiche);
    expect(session.etablissement).toBe(compte.etablissement);
    await controler(page, 'Accueil de Télésoin ouvert depuis VHP');
  });

  test('PV-02 — module SAD inactif : entrée refusée, la page dit à qui s’adresser', async ({ page }) => {
    test.skip(!HOTE, 'OVH_VHP_HOTE requis pour changer l’état du module.');
    await ouvrirLePortail(page);
    try {
      module('inactif');
      await page.waitForTimeout(DONNEES.cacheEnMs);
      await seConnecterATelesoinParVhp(page);
      await expect(page).toHaveURL(/\/connexion/);
      await expect(page.getByRole('alert')).toContainText(DONNEES.refus);
      expect((await page.request.get('/api/session')).status()).toBe(401);
      await controler(page, 'Connexion refusée, module SAD inactif');
    } finally {
      module('actif');
    }
    await page.waitForTimeout(DONNEES.cacheEnMs);
    await seConnecterATelesoinParVhp(page);
    await expect(page).toHaveURL(/\/(accueil|tableau-bord)/, { timeout: 30_000 });
  });

  test('PV-03 — les adresses de service de VHP sont fermées à l’Internet', async ({ request }) => {
    expect((await request.get(DONNEES.relaisInterne)).status()).toBe(403);
  });
});
