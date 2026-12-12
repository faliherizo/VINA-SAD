import { Page, expect, test } from '@playwright/test';
import path from 'node:path';
import { pathToFileURL } from 'node:url';

import DONNEES from '../donnees/releve-des-horaires.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Critère 17.6 du Devis (US-622, ADR-0231) : l'administration accorde le scope du relevé au client de l'organisme, et
 * la page HTML que ce client dépose chaque jour se lit hors ligne, accessible et sans superposition.
 *
 * <p>Cas : `releve-des-horaires.cas.md`; données : `donnees/releve-des-horaires.json`. La page est rendue par le
 * module même du client (`telesoin/outils/releve-des-horaires/html.mjs`), sans serveur ni réseau.
 */

const LARGEURS = [
  { nom: 'téléphone S21', largeur: 360, hauteur: 800 },
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

const MODULE_HTML = pathToFileURL(
  path.resolve(__dirname, '../../../outils/releve-des-horaires/html.mjs'),
).href;

async function pageDuReleve(releve: unknown): Promise<string> {
  const { rendreLeHtml } = await import(MODULE_HTML);
  return rendreLeHtml(releve);
}

async function verifierAChaqueLargeur(page: Page, ecran: string, cible: number): Promise<void> {
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierLAccessibilite(page, `${ecran} — ${nom}`);
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, cible);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

/** Les messages de la coquille peuvent recouvrir un bouton : on les ferme avant de mesurer. */
async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
  await expect(fermer).toHaveCount(0);
}

test.describe('Relevé quotidien des horaires (critère 17.6, US-622)', () => {
  test('CE-RH-01 — l’administration accorde le seul scope du relevé au client de l’organisme', async ({ page }) => {
    test.slow();
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await page.goto('/clients-externes');
    await expect(page.getByRole('heading', { name: 'Clients de l’API externe', level: 1 })).toBeVisible();

    await page.getByLabel('Identifiant du client chez l’émetteur').fill('releve-des-horaires');
    await page.getByLabel('Compte de service').fill('svc.releve');
    const scopes = page.getByRole('group', { name: 'Scopes accordés' });
    await scopes.getByRole('checkbox', { name: new RegExp(DONNEES.scope.code.replaceAll('.', '\\.')) }).check();
    await page.getByRole('button', { name: 'Enregistrer le client' }).click();

    const client = page.getByRole('region', { name: 'releve-des-horaires' });
    await expect(client).toBeVisible();
    await expect(client).toContainText(`${DONNEES.scope.code} — ${DONNEES.scope.libelle}`);
    await expect(client).not.toContainText('telesoin.demandes.lire');
    await fermerLesMessages(page);
    await verifierAChaqueLargeur(page, 'Clients externes — client du relevé enregistré', 24);
  });

  test('CE-RH-02 à 04 — la page du relevé se lit hors ligne, au clavier, en thème clair et sombre', async ({ page }) => {
    test.slow();
    await page.setContent(await pageDuReleve(DONNEES.releve));

    await expect(page.getByRole('heading', { level: 1 })).toHaveText(
      "Relevé des horaires de l'établissement CISSS-GASPESIE",
    );
    await expect(page.getByText(/4 rendez-vous/)).toBeVisible();
    const sommaire = page.getByRole('navigation', { name: 'Jours du relevé' });
    await expect(sommaire.getByRole('link')).toHaveCount(3);
    await expect(page.getByRole('heading', { level: 2 })).toHaveCount(3);
    const louise = page.getByRole('article', { name: /09:00–09:45 · Louise Tremblay/ });
    await expect(louise).toContainText('Julie Tremblay');
    await expect(louise).toContainText('12, rue des Érables, Gaspé (Québec) G4X 1A1');
    await expect(louise).toContainText('Rappeler la pharmacie');
    await verifierAChaqueLargeur(page, 'Relevé des horaires — thème clair', 44);

    const mardi = sommaire.getByRole('link', { name: /mardi 15 décembre 2026/ });
    await mardi.focus();
    await page.keyboard.press('Enter');
    await expect(page.locator(':target')).toHaveText('mardi 15 décembre 2026');

    await page.emulateMedia({ colorScheme: 'dark' });
    await verifierAChaqueLargeur(page, 'Relevé des horaires — thème sombre', 44);
  });

  test('CE-RH-05 — un relevé vide le dit, sans sommaire', async ({ page }) => {
    await page.setContent(await pageDuReleve({ ...DONNEES.releve, rendezVous: [] }));

    await expect(page.getByText('Aucun rendez-vous dans la fenêtre relevée.')).toBeVisible();
    await expect(page.getByRole('navigation')).toHaveCount(0);
    await verifierAChaqueLargeur(page, 'Relevé des horaires — vide', 44);
  });
});
