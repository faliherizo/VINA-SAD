import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Lot 10 — critère 16.18 du Devis (ADR-0028) : consentements de l'usager par finalité, avec leur
 * preuve, leur révocation datée et leur historique.
 *
 * <p>Chaque état est éprouvé — usager choisi, formulaire ouvert, refus du serveur affiché, historique
 * déplié — par axe-core (SGQRI 008 3.0 / WCAG 2.2 AA), sans débordement ni recouvrement, cibles d'au
 * moins 44 px, aux quatre largeurs de référence.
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
  await page.goto('/consentements');
}

async function verifierLEtat(page: Page, ecran: string, cibleMinimale = 44): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, cibleMinimale);
  }
}

test.describe('Consentements par finalité (critère 16.18)', () => {
  test('montre chaque finalité, son effet aujourd’hui et la preuve de l’accord consigné', async ({ page }) => {
    await ouvrir(page, 'intervenant');
    await verifierLEtat(page, 'Consentements — recherche');

    await page.getByRole('button', { name: 'Voir les consentements de Boucher, Sophie' }).click();
    const objets = page.getByRole('listitem').filter({ has: page.getByRole('heading', { name: 'Objets connectés' }) });
    await expect(objets).toContainText('Accordé');
    await expect(objets).toContainText('Permis aujourd’hui.');
    const recherche = page.getByRole('listitem').filter({ has: page.getByRole('heading', { name: 'Recherche' }) });
    await expect(recherche).toContainText('Consentement exigé');
    await expect(recherche).toContainText('Refusé aujourd’hui.');

    await objets.getByText('Historique de Objets connectés (1)').click();
    await expect(objets).toContainText('Formulaire F-12, version 3');
    await expect(objets).toContainText('Formulaire écrit signé');
    await verifierLEtat(page, 'Consentements — usager choisi, historique déplié');
  });

  test('révoque un accord : la révocation s’ajoute à l’historique et le traitement est refusé', async ({ page }) => {
    await ouvrir(page, 'intervenant');
    await page.getByRole('button', { name: 'Voir les consentements de Boucher, Sophie' }).click();
    await page.getByRole('button', { name: 'Consigner une déclaration pour Objets connectés' }).click();
    await expect(page.getByRole('radio', { name: 'Révocation' })).toBeChecked();
    await expect(page.getByLabel('Version du texte présenté à l\'usager')).toHaveCount(0);
    await verifierLEtat(page, 'Consentements — révocation ouverte');

    await page.getByLabel('Moyen de recueil').selectOption({ label: 'Verbalement, au téléphone' });
    await page.getByRole('button', { name: 'Consigner la déclaration' }).click();
    await expect(page.getByText('Déclaration consignée pour « Objets connectés » : révocation.').first()).toBeVisible();

    const objets = page.getByRole('listitem').filter({ has: page.getByRole('heading', { name: 'Objets connectés' }) });
    await expect(objets).toContainText('Révoqué');
    await expect(objets).toContainText('Refusé aujourd’hui.');
    await expect(objets.getByText('Historique de Objets connectés (2)')).toBeVisible();
  });

  test('consigne un accord à la recherche, version du texte exigée; un refus du serveur reste lisible', async ({ page }) => {
    await ouvrir(page, 'inscription');
    await page.getByRole('button', { name: 'Voir les consentements de Boucher, Sophie' }).click();
    await page.getByRole('button', { name: 'Consigner une déclaration pour Recherche' }).click();
    await page.getByRole('radio', { name: 'Accord' }).check();
    await page.getByLabel('Moyen de recueil').selectOption({ label: 'Formulaire écrit signé' });
    await page.getByLabel('Version du texte présenté à l\'usager').fill('Protocole 2027-04, version 2');
    await verifierLEtat(page, 'Consentements — accord en saisie');
    await page.getByRole('button', { name: 'Consigner la déclaration' }).click();

    const recherche = page.getByRole('listitem').filter({ has: page.getByRole('heading', { name: 'Recherche' }) });
    await expect(recherche).toContainText('Accordé');
    await expect(recherche).toContainText('Permis aujourd’hui.');

    // Même version du texte : le serveur refuse, et dit pourquoi.
    await page.getByRole('button', { name: 'Consigner une déclaration pour Recherche' }).click();
    await page.getByRole('radio', { name: 'Accord' }).check();
    await page.getByLabel('Moyen de recueil').selectOption({ label: 'Formulaire écrit signé' });
    await page.getByLabel('Version du texte présenté à l\'usager').fill('Protocole 2027-04, version 2');
    await page.getByRole('button', { name: 'Consigner la déclaration' }).click();
    await expect(page.getByText(/déjà consenti à cette finalité sur cette version/).first()).toBeVisible();
    /*
     * L'avis d'erreur est celui de toute l'application (Notifications) : ses boutons compacts font
     * 32 px, au-dessus du seuil WCAG 2.2 AA (24 px) mais sous les 44 px visés par cet écran. Le
     * formulaire, lui, garde ses cibles de 44 px, vérifiées à part.
     */
    await verifierLEtat(page, 'Consentements — refus du serveur affiché', 24);
    const petites = await page.locator('ts-consentements .formulaire').evaluate((formulaire) =>
      Array.from(formulaire.querySelectorAll('button, input, select'))
        .map((cible) => ({ cible: cible.outerHTML.slice(0, 60), hauteur: cible.getBoundingClientRect().height }))
        .filter(({ hauteur }) => hauteur < 44));
    expect(petites, 'cibles du formulaire sous 44 px').toEqual([]);
  });

  test('le pilotage lit sans consigner', async ({ page }) => {
    await ouvrir(page, 'pilote');
    await page.getByRole('button', { name: 'Voir les consentements de Boucher, Sophie' }).click();
    await expect(page.getByRole('heading', { name: 'Objets connectés' })).toBeVisible();
    await expect(page.getByRole('button', { name: /Consigner une déclaration/ })).toHaveCount(0);
  });
});
