import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/onglets-fiche-chronologie-documents.json' with { type: 'json' };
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
 * US-570 (ADR-0181, note 3; maquette E05 et E06) : les onglets Fiche, Chronologie et Documents de l'espace de
 * l'usager — NAM masqué par défaut et geste « Afficher le NAM » journalisé (Q-E05-2), filtres de la chronologie en
 * recherche nommée, export du dossier décrit avant le geste. Cas : `onglets-fiche-chronologie-documents.cas.md`;
 * données : `donnees/onglets-fiche-chronologie-documents.json`.
 */
const { usager: USAGER, fiche: FICHE, chronologie: CHRONOLOGIE, documents: DOCUMENTS } = DONNEES;
const AFFICHAGE_DU_NAM = `**/api/registre-usagers/${USAGER}/fiche/affichage-du-nam`;

async function verifierLEtat(page: Page, etat: string, cibleMinimale = 24): Promise<void> {
  await verifierLAccessibilite(page, etat);
  const { width, height } = page.viewportSize() ?? { width: 1280, height: 800 };
  for (const { nom, largeur, hauteur } of DONNEES.largeurs) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${etat} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${etat} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${etat} — ${nom}`);
    await verifierLesCibles(page, `${etat} — ${nom}`, cibleMinimale);
  }
  await page.setViewportSize({ width, height });
}

async function ouvrir(page: Page, compte: NomDeCompte, onglet: string): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.goto(`/usagers/${USAGER}/${onglet}`);
}

/** Compte les demandes d'affichage du NAM, rendues comme le serveur (ou refusées). */
async function compterLesAffichages(page: Page, refus = false): Promise<() => number> {
  let demandes = 0;
  await page.route(AFFICHAGE_DU_NAM, async (route) => {
    expect(route.request().method()).toBe('POST');
    demandes++;
    await (refus
      ? route.fulfill({ status: 403, json: { detail: 'Accès refusé.' } })
      : route.fulfill({ json: { nam: FICHE.namEntier.replace(/-/g, ''), namFormate: FICHE.namEntier } }));
  });
  return () => demandes;
}

test.describe('Onglet Fiche — NAM masqué par défaut (Q-E05-2)', () => {
  test('CE-570-01 à 03 — masqué, affiché par un geste compté, masqué de nouveau sans demande', async ({ page }) => {
    await ouvrir(page, 'intervenant', 'fiche');
    // Après la doublure commune : la dernière route enregistrée l'emporte.
    const demandes = await compterLesAffichages(page);

    await expect(page.getByRole('heading', { level: 1 })).toHaveCount(1);
    // Le bandeau dit aussi le NAM masqué : les attentes portent sur la carte de la fiche.
    const identite = page.getByRole('region', { name: 'Identité et coordonnées' });
    await expect(identite.getByText(FICHE.namMasque)).toBeVisible();
    await expect(identite.getByText(FICHE.namMasqueAccessible)).toBeAttached();
    await expect(page.getByText(FICHE.namEntier)).toHaveCount(0);
    for (const titre of FICHE.titresAbsents) {
      await expect(page.getByRole('heading', { name: titre })).toHaveCount(0);
    }
    await expect(page.getByRole('link', { name: FICHE.lienHistorique })).toBeVisible();
    expect(demandes()).toBe(0);
    await verifierLEtat(page, 'Fiche — NAM masqué');

    await identite.getByRole('button', { name: FICHE.afficher }).click();
    await expect(identite.getByText(FICHE.namEntier)).toBeVisible();
    await expect(identite.getByText(FICHE.aide)).toBeVisible();
    expect(demandes()).toBe(1);
    await verifierLEtat(page, 'Fiche — NAM affiché');

    await identite.getByRole('button', { name: FICHE.masquer }).click();
    await expect(identite.getByText(FICHE.namMasque)).toBeVisible();
    await expect(page.getByText(FICHE.namEntier)).toHaveCount(0);
    expect(demandes()).toBe(1);
  });

  test('CE-570-04 — un refus du serveur est dit, et le NAM reste masqué', async ({ page }) => {
    await ouvrir(page, 'intervenant', 'fiche');
    await compterLesAffichages(page, true);

    const identite = page.getByRole('region', { name: 'Identité et coordonnées' });
    await identite.getByRole('button', { name: FICHE.afficher }).click();
    await expect(identite.getByRole('alert').filter({ hasText: FICHE.indisponible })).toBeVisible();
    await expect(identite.getByText(FICHE.namMasque)).toBeVisible();
    await verifierLEtat(page, 'Fiche — affichage du NAM refusé');
  });
});

test.describe('Onglet Chronologie — filtres en recherche nommée', () => {
  test('CE-570-05 — sur téléphone, les filtres sont repliés derrière leur bouton', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await ouvrir(page, 'intervenant', 'chronologie');

    await expect(page.getByRole('heading', { level: 2, name: CHRONOLOGIE.titre })).toBeVisible();
    await expect(page.getByRole('search', { name: CHRONOLOGIE.filtres })).toHaveCount(0);
    await expect(page.getByRole('button', { name: /^Filtres/ })).toHaveAttribute('aria-expanded', 'false');
  });

  test('CE-570-06 et 07 — ouverts d’emblée sur un portable; un filtre sans résultat propose de l’effacer', async ({ page }) => {
    test.slow();
    await page.setViewportSize({ width: 1280, height: 800 });
    await ouvrir(page, 'intervenant', 'chronologie');

    const recherche = page.getByRole('search', { name: CHRONOLOGIE.filtres });
    await expect(recherche).toBeVisible();
    await expect(page.getByRole('status').filter({ hasText: CHRONOLOGIE.annonce })).toBeVisible();
    const liste = page.getByRole('list', { name: 'Éléments de la chronologie' });
    await expect(liste.getByRole('article').first().getByRole('heading', { level: 3 })).toBeVisible();
    await verifierLEtat(page, 'Chronologie — filtres ouverts');

    await recherche.getByRole('button', { name: CHRONOLOGIE.plusDeFiltres }).click();
    await expect(recherche.getByLabel('Auteur (identifiant du compte)')).toBeVisible();
    await verifierLEtat(page, 'Chronologie — plus de filtres');

    await recherche.getByLabel('Texte cherché').fill(CHRONOLOGIE.texteSansResultat);
    await recherche.getByRole('button', { name: 'Appliquer les filtres' }).click();
    const vide = liste.getByText(CHRONOLOGIE.sansResultat);
    await expect(vide).toBeVisible();
    await verifierLEtat(page, 'Chronologie — aucun résultat');

    await liste.getByRole('button', { name: CHRONOLOGIE.effacer }).click();
    await expect(liste.getByRole('article').first()).toBeVisible();
  });
});

test.describe('Onglet Documents — pièces jointes et export décrit', () => {
  test('CE-570-08 — l’intervenante lit et joint les pièces, sans export', async ({ page }) => {
    await ouvrir(page, 'intervenant', 'documents');

    await expect(page.getByRole('heading', { level: 2, name: DOCUMENTS.titre, exact: true })).toBeVisible();
    await expect(page.getByRole('heading', { name: DOCUMENTS.pieces, exact: true })).toBeVisible();
    await expect(page.getByRole('heading', { name: DOCUMENTS.export })).toHaveCount(0);
    await verifierLEtat(page, 'Documents — intervenante');
  });

  test('CE-570-09 — le pilotage lit ce que contient l’archive avant de l’exporter', async ({ page }) => {
    await ouvrir(page, 'pilote', 'documents');

    const carte = page.getByRole('region', { name: DOCUMENTS.export });
    await expect(carte).toBeVisible();
    await expect(carte.getByRole('listitem')).toHaveText(DOCUMENTS.contenu);
    await expect(carte.getByRole('button', { name: DOCUMENTS.exporter })).toBeVisible();
    await verifierLEtat(page, 'Documents — pilotage', 44);
  });
});
