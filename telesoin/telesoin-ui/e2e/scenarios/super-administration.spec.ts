import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/super-administration.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import { simulerLaSuperAdministration } from '../librairie/super-administration-simulee';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
} from '../librairie/mise-en-page';

/**
 * ADR-0204 — espace de super-administration de l'établissement (super-administration.cas.md) : ses modules, ses
 * demandes de soutien par priorité P1 à P4, ses comptes. Chaque état est contrôlé par axe-core et aux quatre
 * largeurs, sans débordement ni recouvrement, cibles de l'écran d'au moins 44 px.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 360, hauteur: 800 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

async function verifierLEtat(page: Page, etat: string): Promise<void> {
  await verifierLAccessibilite(page, etat);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${etat} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${etat} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${etat} — ${nom}`);
    const petites = await page.locator('ts-super-administration').evaluate((ecran) =>
      Array.from(ecran.querySelectorAll('button, a'))
        .map((cible) => ({ cible: cible.outerHTML.slice(0, 60), hauteur: cible.getBoundingClientRect().height }))
        .filter(({ hauteur }) => hauteur > 0 && hauteur < 44));
    expect(petites, `${etat} — ${nom} : cibles sous 44 px`).toEqual([]);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

function ligneDuModule(page: Page, libelle: string) {
  return page.locator('li.module').filter({ has: page.locator('.module__libelle', { hasText: libelle }) });
}

test.describe('Super-administration de l’établissement (ADR-0204)', () => {
  test('SA-1 à SA-7 — le menu y mène; soutien par priorité, comptes, modules réglés et gardés', async ({ page }) => {
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await simulerLaSuperAdministration(page);
    await page.goto('/accueil');

    const navigation = page.getByRole('navigation', { name: 'Navigation principale' });
    await navigation.getByRole('link', { name: 'Administration', exact: true }).click();
    await navigation.getByRole('link', { name: /Super-administration de l’établissement/ }).click();
    await expect(page).toHaveURL(/\/super-administration$/);
    await expect(page.getByRole('heading', { name: 'Super-administration de l’établissement', level: 1 })).toBeVisible();

    const priorites = page.locator('li.priorite');
    await expect(priorites).toHaveCount(DONNEES.comptesParPriorite.length);
    for (const [rang, [nom, nombre]] of DONNEES.comptesParPriorite.entries()) {
      await expect(priorites.nth(rang).locator('.priorite__nom')).toHaveText(nom);
      await expect(priorites.nth(rang).locator('.priorite__nombre')).toHaveText(nombre);
    }
    await expect(page.locator('.comptes')).toHaveText(DONNEES.resumeDesComptes);
    await expect(page.getByText(DONNEES.verrous)).toBeVisible();
    await expect(page.getByRole('link', { name: 'Gérer les comptes' })).toHaveAttribute('href', '/administration');
    await expect(ligneDuModule(page, 'Plateforme').locator('.module__etat')).toHaveText('Socle, toujours actif');
    await expect(ligneDuModule(page, 'Plateforme').getByRole('button')).toHaveCount(0);
    await verifierLEtat(page, 'Super-administration — ouverte');

    // SA-4 : un module requis par un autre, actif, ne se retire pas; le refus le dit.
    await ligneDuModule(page, 'Contenu éducatif').getByRole('button', { name: /Désactiver/ }).click();
    const confirmation = page.getByRole('dialog', { name: 'Désactiver un module' });
    await expect(confirmation).toContainText('« Contenu éducatif » ne sera plus offert à votre établissement');
    await verifierLEtat(page, 'Super-administration — confirmation ouverte');
    await confirmation.getByRole('button', { name: 'Désactiver', exact: true }).click();
    await expect(page.getByText(DONNEES.refusRequis).first()).toBeVisible();
    await expect(ligneDuModule(page, 'Contenu éducatif').locator('.module__etat')).toHaveText('Actif');
    await verifierLEtat(page, 'Super-administration — refus affiché');

    // SA-5 : l'assistance d'abord, puis le contenu éducatif.
    for (const libelle of ['Assistance par IA', 'Contenu éducatif']) {
      await ligneDuModule(page, libelle).getByRole('button', { name: /Désactiver/ }).click();
      await page.getByRole('dialog', { name: 'Désactiver un module' })
        .getByRole('button', { name: 'Désactiver', exact: true }).click();
      await expect(ligneDuModule(page, libelle).locator('.module__etat')).toHaveText('Inactif');
    }
    await expect(page.getByText('Modules mis à jour').first()).toBeVisible();

    // SA-6
    await ligneDuModule(page, 'Rapports et indicateurs').getByRole('button', { name: /Activer/ }).click();
    await expect(ligneDuModule(page, 'Rapports et indicateurs').locator('.module__etat')).toHaveText('Actif');
    await verifierLEtat(page, 'Super-administration — modules réglés');
  });

  test('SA-8 — un intervenant n’y entre pas, et rien n’est lu', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    const lectures = await simulerLaSuperAdministration(page);
    await page.goto('/super-administration');

    await expect(page.locator('strong', { hasText: 'Écran non accessible' }).first()).toBeVisible();
    await expect(page).toHaveURL(/\/accueil$/);
    expect(lectures).toEqual([]);
  });
});
