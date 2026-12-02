import { Page, expect, test } from '@playwright/test';

import donnees from '../donnees/vue-d-ensemble-des-etablissements.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import { verifierAucunElementColle } from '../librairie/espacements-et-focus';
import {
  LARGEURS,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
} from '../librairie/mise-en-page';

/**
 * US-587 — Devis 13.8, 13.2 (ADR-0190) : la vue d'ensemble des établissements pour l'exploitation, ses filtres et son
 * export. Cas : `vue-d-ensemble-des-etablissements.cas.md`.
 */

const VUE = '/exploitation/vue-d-ensemble';
const CIBLE_MINIMALE = 44;

/**
 * Toute cible interactive de l'écran — formulaire et tableau, hors coquille commune — atteint 44 px : la consigne de
 * cette story, plus exigeante que le seuil AA de 24 px que la coquille respecte déjà.
 */
async function verifierLesCiblesDeLEcran(page: Page, ecran: string): Promise<void> {
  const tropPetites = await page.locator('main').evaluate((principal, seuil) =>
    Array.from(principal.querySelectorAll('button, a[href], input, select, textarea'))
      .filter((element) => {
        const boite = element.getBoundingClientRect();
        const style = window.getComputedStyle(element);
        return boite.width > 0 && boite.height > 0 && style.visibility !== 'hidden' && style.display !== 'inline'
          && boite.height < seuil;
      })
      .map((element) => `${element.tagName.toLowerCase()}#${element.id} (${Math.round(element.getBoundingClientRect().height)} px)`),
  CIBLE_MINIMALE);
  expect(tropPetites, `Cibles de moins de ${CIBLE_MINIMALE} px sur « ${ecran} »`).toEqual([]);
}

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCiblesDeLEcran(page, `${ecran} — ${nom}`);
    await verifierAucunElementColle(page, `${ecran} — ${nom}`);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

async function ouvrirLaVue(page: Page): Promise<void> {
  await seConnecter(page, 'exploitation');
  await simulerLApi(page);
  await page.goto(VUE);
  await expect(page.locator('caption')).toHaveText('Établissements retenus : 4 sur 4');
}

test.describe('Vue d’ensemble des établissements (Devis 13.8, 13.2; US-587)', () => {
  test('CE-V1 — l’exploitation la trouve au menu et lit chaque établissement d’un coup d’œil', async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation');
    const navigation = page.getByRole('navigation', { name: 'Navigation principale' });
    await navigation.getByRole('link', { name: 'Administration', exact: true }).click();
    await navigation.getByRole('link', { name: /Vue d’ensemble des établissements/ }).click();
    await expect(page).toHaveURL(/\/exploitation\/vue-d-ensemble$/);
    await expect(page.getByRole('heading', { name: 'Vue d’ensemble des établissements', level: 1 })).toBeVisible();

    const tableau = page.getByRole('table', { name: 'Établissements retenus : 4 sur 4' });
    await expect(tableau.getByRole('columnheader')).toHaveText(['Établissement', 'État',
      'Licences utilisées / plafond', 'Modules actifs', 'Administrateurs actifs', 'Dernier incident']);
    const capitale = tableau.getByRole('row', { name: /SQ-CN/ });
    await expect(capitale).toContainText('Actif');
    await expect(capitale).toContainText('18 / 20');
    await expect(capitale).toContainText('En alerte (seuil 90 %)');
    await expect(capitale).toContainText('telesuivi');
    await expect(capitale).toContainText('SOU-2026-000042');
    await expect(capitale).toContainText('En cours');
    const nouvel = tableau.getByRole('row', { name: /SQ-NEW/ });
    await expect(nouvel).toContainText('0 — sans plafond');
    await expect(nouvel).toContainText('Aucun administrateur actif');
    await expect(nouvel).toContainText('Aucun incident');
    await expect(tableau.getByRole('row', { name: /SQ-EST/ })).toContainText('Plafond atteint');
    await expect(page.getByText(/Aucun quota d’envoi ni de stockage n’est fixé par établissement/)).toBeVisible();
    await verifierLEtat(page, 'Vue d’ensemble — tous les établissements');
  });

  test('CE-V2 — les filtres cumulés passent au serveur et l’annonce le dit', async ({ page }) => {
    await ouvrirLaVue(page);

    const demande = page.waitForRequest((requete) => {
      const adresse = new URL(requete.url());
      return adresse.pathname.endsWith('/api/exploitation/vue-d-ensemble')
        && adresse.searchParams.get('etat') === 'SUSPENDU' && adresse.searchParams.get('licencesEnAlerte') === 'true';
    });
    await page.getByLabel('État', { exact: true }).selectOption('SUSPENDU');
    await page.getByLabel('Licences', { exact: true }).selectOption('alerte');
    await page.getByRole('button', { name: 'Afficher' }).click();
    await demande;

    await expect(page.locator('caption')).toHaveText('Établissements retenus : 1 sur 4');
    await expect(page.getByRole('status').filter({ hasText: '1 établissement(s) retenu(s) sur 4.' })).toBeAttached();
    await verifierLEtat(page, 'Vue d’ensemble — suspendus en alerte');
  });

  test('CE-V3 — une recherche sans résultat le dit, et le formulaire reste utilisable', async ({ page }) => {
    await ouvrirLaVue(page);

    await page.getByLabel('Code ou nom', { exact: true }).fill('zzz');
    await page.getByRole('button', { name: 'Afficher' }).click();

    await expect(page.getByText('Aucun établissement ne répond à ces filtres.')).toBeVisible();
    await expect(page.getByRole('table')).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'Afficher' })).toBeEnabled();
    await verifierLEtat(page, 'Vue d’ensemble — aucun retenu');
  });

  test('CE-V4 — l’export CSV reprend les filtres et s’enregistre', async ({ page }) => {
    await ouvrirLaVue(page);
    await page.getByLabel('Administration', { exact: true }).selectOption('aucun');

    const demande = page.waitForRequest((requete) => {
      const adresse = new URL(requete.url());
      return adresse.pathname.endsWith('/api/exploitation/vue-d-ensemble/export')
        && adresse.searchParams.get('sansAdministrateurActif') === 'true';
    });
    const telechargement = page.waitForEvent('download');
    await page.getByRole('button', { name: 'Exporter en CSV' }).click();
    await demande;
    expect((await telechargement).suggestedFilename()).toBe('vue-d-ensemble-des-etablissements.csv');

    await expect(page.getByText('Export enregistré').first()).toBeVisible();
    await verifierLEtat(page, 'Vue d’ensemble — export enregistré');
  });

  test('CE-V5 — une recherche trop longue est refusée; l’écran reste utilisable', async ({ page }) => {
    await ouvrirLaVue(page);

    await page.getByLabel('Code ou nom', { exact: true }).fill('a'.repeat(101));
    await page.getByRole('button', { name: 'Afficher' }).click();

    await expect(page.getByText(donnees.refusRecherche.detail).first()).toBeVisible();
    await expect(page.getByRole('button', { name: 'Afficher' })).toBeEnabled();
    await verifierLEtat(page, 'Vue d’ensemble — refus');
  });
});
