import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/historique-des-echanges.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import { DEMANDE_SUIVIE, simulerLesEquipesDesDemandes } from '../librairie/demandes-simulees';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * US-599 (ADR-0196; addenda 2, Q21) : l'historique des échanges avec les partenaires — une seule chronologie, qui
 * (personne et organisation), quand, quoi — lue depuis la demande par l'établissement et dépliée sous une orientation
 * reçue dans le portail. Cas : `historique-des-echanges.cas.md`; données : `donnees/historique-des-echanges.json`.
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

const chronologie = (page: Page) => page.getByRole('list', { name: DONNEES.liste });

test.describe('Historique des échanges avec les partenaires (US-599)', () => {
  test('CE-599-01 et 02 — depuis la demande : la carte paraît une fois la demande orientée vers un partenaire', async ({ page }) => {
    const e = DONNEES.etablissement;
    await seConnecter(page, e.compte as NomDeCompte);
    await simulerLApi(page);
    await simulerLesEquipesDesDemandes(page);
    await page.goto(`/demandes/${DEMANDE_SUIVIE}`);
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
    await expect(page.getByRole('heading', { name: DONNEES.titre })).toHaveCount(0);

    const statut = await page.evaluate(async ({ demande, partenaire, motif }) => (await fetch(
      `/api/demandes/${demande}/orientations`, { method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ partenaire, motif }) })).status, { demande: DEMANDE_SUIVIE, partenaire: e.partenaire,
      motif: e.motif });
    expect(statut).toBe(201);
    await page.reload();

    await expect(page.getByRole('heading', { level: 2, name: DONNEES.titre })).toBeVisible();
    const lignes = chronologie(page).getByRole('listitem');
    await expect(lignes).toHaveCount(e.natures.length);
    for (const [rang, nature] of e.natures.entries()) {
      await expect(lignes.nth(rang)).toContainText(nature);
    }
    for (const texte of [...e.cotes, ...e.qui, ...e.contenus]) {
      await expect(chronologie(page)).toContainText(texte);
    }
    await verifierLEtat(page, 'US-599 — demande, échanges avec les partenaires');
  });

  test('CE-599-03 à 05 — au portail : déplié sous la demande orientée, il suit les échanges', async ({ page }) => {
    const p = DONNEES.portail;
    await ouvrir(page, p.compte as NomDeCompte, '/portail-partenaire');
    const bascule = page.getByRole('button', { name: p.bascule });
    await expect(bascule).toHaveAttribute('aria-expanded', 'false');

    await bascule.click();
    await expect(bascule).toHaveAttribute('aria-expanded', 'true');
    await expect(page.getByRole('heading', { level: 3, name: DONNEES.titre })).toBeVisible();
    await expect(chronologie(page).getByRole('listitem')).toHaveCount(1);
    await expect(chronologie(page)).toContainText(p.natures[0]);
    await verifierLEtat(page, 'US-599 — portail, historique déplié');

    await page.getByRole('button', { name: p.commenter }).click();
    await page.getByLabel('Commentaire', { exact: true }).fill(p.commentaire);
    await page.getByRole('button', { name: 'Envoyer' }).click();
    await bascule.click();
    await bascule.click();
    await expect(chronologie(page).getByRole('listitem')).toHaveCount(2);
    await expect(chronologie(page).getByRole('listitem').nth(1)).toContainText(p.natures[1]);
    await expect(chronologie(page).getByRole('listitem').nth(1)).toContainText('Partenaire');
    await expect(chronologie(page)).toContainText(p.commentaire);

    await bascule.click();
    await expect(bascule).toHaveAttribute('aria-expanded', 'false');
    await expect(chronologie(page)).toHaveCount(0);
  });
});
