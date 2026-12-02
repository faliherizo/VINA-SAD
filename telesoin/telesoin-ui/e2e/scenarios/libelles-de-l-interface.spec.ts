import { Page, expect, test } from '@playwright/test';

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
 * Critère 1.2 du Devis (ADR-0087, US-438) : l'administration de l'établissement renomme un menu de
 * l'interface, par clé et par langue; la coquille l'affiche aussitôt, sans redémarrage; elle revient au
 * libellé livré. Les refus du serveur (HTML, paramètre perdu) se lisent dans la région « Messages ».
 *
 * <p>Chaque état (liste, champ ouvert, refus affiché, historique déplié) est éprouvé : axe-core sans violation
 * (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement ni recouvrement, cibles d'au moins 24 px, aux quatre
 * largeurs.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

const MENU = 'coquille.rubrique.administration';

async function ouvrir(page: Page): Promise<void> {
  await seConnecter(page, 'administration');
  await simulerLApi(page);
  await page.goto('/libelles-de-l-interface');
  await expect(page.getByRole('heading', { name: 'Libellés de l’interface', level: 1 })).toBeVisible();
}

/** Les messages de la coquille peuvent recouvrir un bouton : on les ferme avant de cliquer ou de mesurer. */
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
    await verifierLesCibles(page, `${ecran} — ${nom}`, 24);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

async function modifier(page: Page, langue: 'Français' | 'Anglais', texte: string): Promise<void> {
  await fermerLesMessages(page);
  await page.getByRole('button', { name: `Modifier — ${MENU} (${langue})`, exact: true }).click();
  await page.getByLabel(`Nouveau libellé (${langue})`).fill(texte);
  await page.getByRole('button', { name: 'Enregistrer' }).click();
}

test.describe('Libellés de l’interface (critère 1.2, US-438)', () => {
  test('cherche, renomme le menu « Administration », le voit changer dans la coquille, puis revient au livré', async ({ page }) => {
    test.slow();
    await ouvrir(page);
    const navigation = page.getByRole('navigation', { name: 'Navigation principale' });
    await expect(navigation.getByRole('link', { name: 'Administration', exact: true })).toBeVisible();
    await verifierLEtat(page, 'Libellés — liste');

    await page.getByLabel('Rechercher un libellé').fill('administration');
    await page.getByRole('button', { name: 'Rechercher', exact: true }).click();
    await expect(page.getByRole('status').filter({ hasText: /libellés?\./ })).toContainText('3 libellés.');

    await page.getByRole('button', { name: `Modifier — ${MENU} (Français)`, exact: true }).click();
    await expect(page.getByLabel('Nouveau libellé (Français)')).toHaveValue('Administration');
    await verifierLEtat(page, 'Libellés — champ ouvert');

    await page.getByLabel('Nouveau libellé (Français)').fill('Gestion');
    await page.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(page.getByText('Votre libellé : Gestion')).toBeVisible();
    await expect(navigation.getByRole('link', { name: 'Gestion', exact: true })).toBeVisible();
    await expect(navigation.getByRole('link', { name: 'Administration', exact: true })).toHaveCount(0);

    await fermerLesMessages(page);
    await page.getByRole('button', { name: `Historique — ${MENU}`, exact: true }).click();
    await expect(page.getByRole('listitem').filter({ hasText: 'Français : « Gestion »' })).toBeVisible();
    await verifierLEtat(page, 'Libellés — historique déplié');

    await page.getByRole('button', { name: `Revenir au libellé livré — ${MENU} (Français)`, exact: true }).click();
    await expect(page.getByRole('listitem').filter({ hasText: 'Français : retour au libellé livré' })).toBeVisible();
    await expect(navigation.getByRole('link', { name: 'Administration', exact: true })).toBeVisible();
  });

  test('un texte HTML est refusé en clair, rien ne change', async ({ page }) => {
    await ouvrir(page);
    await modifier(page, 'Français', '<b>Gestion</b>');
    await expect(page.getByRole('region', { name: 'Messages' })).toContainText('texte seul');
    await expect(page.getByText('Votre libellé : <b>Gestion</b>')).toHaveCount(0);
    await verifierLEtat(page, 'Libellés — refus HTML');
  });

  test('le bandeau doit garder son paramètre {{environnement}}', async ({ page }) => {
    await ouvrir(page);
    await expect(page.getByText('Paramètres à garder : {{environnement}}').first()).toBeVisible();
    await page.getByRole('button', { name: 'Modifier — coquille.environnement.bandeau (Français)' }).click();
    await page.getByLabel('Nouveau libellé (Français)').fill('Données fictives');
    await page.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(page.getByRole('region', { name: 'Messages' })).toContainText('{{environnement}}');
    await verifierLEtat(page, 'Libellés — paramètre perdu');
  });

  test('une recherche sans résultat le dit', async ({ page }) => {
    await ouvrir(page);
    await page.getByLabel('Rechercher un libellé').fill('introuvable');
    await page.getByRole('button', { name: 'Rechercher', exact: true }).click();
    await expect(page.getByText('Aucun libellé ne correspond.')).toBeVisible();
    await verifierLEtat(page, 'Libellés — aucun résultat');
  });
});
