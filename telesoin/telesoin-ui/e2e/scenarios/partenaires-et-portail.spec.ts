import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/partenaires-et-portail.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';
import { restreindreLePortail } from '../librairie/partenaires-simules';

/**
 * US-578 (ADR-0181, note 11; maquette E13) : la page « Partenaires » côté établissement — le répertoire et les mandats
 * en cours, deux vues à leur adresse — et le portail partenaire dans l'ordre de la maquette : portée, sections, avis
 * dits en mots et menant à ce qu'ils désignent, demandes, mandats, visites, plans, disponibilités, documents, échanges.
 * Cas : `partenaires-et-portail.cas.md`; données : `donnees/partenaires-et-portail.json`.
 */

async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  while ((await fermer.count()) > 0) {
    await fermer.first().click({ timeout: 2_000 }).catch(() => undefined);
  }
}

async function verifierLEtat(page: Page, etat: string): Promise<void> {
  await fermerLesMessages(page);
  await verifierLAccessibilite(page, etat);
  const { width, height } = page.viewportSize() ?? { width: 1280, height: 800 };
  for (const { nom, largeur, hauteur } of DONNEES.largeurs) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${etat} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${etat} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${etat} — ${nom}`);
    await verifierLesCibles(page, `${etat} — ${nom}`, 44);
  }
  await page.setViewportSize({ width, height });
}

async function ouvrir(page: Page, compte: NomDeCompte, chemin: string): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.goto(chemin);
}

const vues = (page: Page) => page.getByRole('navigation', { name: DONNEES.etablissement.navigation, exact: true });
const sections = (page: Page) => page.getByRole('navigation', { name: DONNEES.portail.navigation, exact: true });

test.describe('Partenaires — vue de l’établissement (E13 a)', () => {
  test('CE-578-01 à 03 — répertoire et mandats en cours, vues à leur adresse, gestes dans le flux', async ({ page }) => {
    const e = DONNEES.etablissement;
    await ouvrir(page, 'pilote', '/partenaires');
    await expect(vues(page).getByRole('link')).toHaveText(e.liens);
    await expect(vues(page).getByRole('link', { name: e.liens[0] })).toHaveAttribute('aria-current', 'page');
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(e.titres.repertoire);
    await expect(page.getByRole('list', { name: e.liste })).toContainText(e.partenaire);
    await verifierLEtat(page, 'E13 a — répertoire');

    await vues(page).getByRole('link', { name: e.liens[1] }).click();
    await expect(page).toHaveURL(/\/mandats-partenaires$/);
    await expect(vues(page).getByRole('link', { name: e.liens[1] })).toHaveAttribute('aria-current', 'page');
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(e.titres.mandats);
    await expect(page.getByRole('main')).toContainText(e.usager);
    for (const sousTitre of e.sousTitres) {
      await expect(page.getByText(sousTitre).first()).toBeVisible();
    }
    await verifierLEtat(page, 'E13 a — mandats en cours');

    await page.getByRole('button', { name: e.ecrire }).click();
    await expect(page.getByRole('form', { name: 'Écrire au partenaire' })).toBeVisible();
    await verifierLEtat(page, 'E13 a — message au partenaire ouvert');
    await page.getByRole('button', { name: 'Annuler' }).click();
    await expect(page.getByRole('form', { name: 'Écrire au partenaire' })).toHaveCount(0);
  });
});

test.describe('Portail partenaire (E13 b)', () => {
  test('CE-578-04 à 09 — portée, sections dans l’ordre, avis en mots qui mènent à ce qu’ils désignent', async ({ page }) => {
    const p = DONNEES.portail;
    await ouvrir(page, 'partenaire', '/portail-partenaire');
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(p.titre);
    await expect(page.getByText(p.portee)).toBeVisible();
    await expect(sections(page).getByRole('link')).toHaveText(p.liens);
    await expect(page.getByRole('heading', { level: 2 }).first()).toHaveText(p.avis.titre);
    const avis = page.getByRole('list', { name: p.avis.liste });
    await expect(avis).toContainText(p.avis.etats[0]);
    await verifierLEtat(page, 'E13 b — portail');

    await page.getByRole('button', { name: p.voirLaDemande }).click();
    await expect(page.locator(':focus')).toContainText('Gagnon, Paul');
    await page.getByRole('button', { name: p.voirLeMandat }).first().click();
    await expect(page.locator(':focus')).toContainText('Tremblay, Louise');

    await sections(page).getByRole('link', { name: p.mandats, exact: true }).click();
    await expect(page).toHaveURL(/#mandats$/);
    await expect(page.locator(':focus')).toHaveText(p.mandats);

    await sections(page).getByRole('link', { name: 'Échanges', exact: true }).click();
    await expect(page).toHaveURL(/\/echanges$/);
  });

  test('CE-578-10 — un type qui n’ouvre que les orientations : sections réduites', async ({ page }) => {
    await seConnecter(page, 'partenaire');
    await simulerLApi(page);
    restreindreLePortail(page, ['ORIENTATIONS']);
    await page.goto('/portail-partenaire');
    await expect(sections(page).getByRole('link')).toHaveText(DONNEES.portail.liensRestreints);
    await verifierLEtat(page, 'E13 b — portail restreint');
  });
});
