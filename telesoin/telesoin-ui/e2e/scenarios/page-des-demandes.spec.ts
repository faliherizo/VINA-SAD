import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/page-des-demandes.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import { simulerLesEquipesDesDemandes } from '../librairie/demandes-simulees';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * US-574 (ADR-0181, note 7; maquettes E02-E04) : la page des demandes et ses trois vues à leur adresse, le filtre
 * par territoire (Q-E02-1), la réception dans le flux, registre d'abord; puis la demande, ses pastilles en mots et
 * ses gestes ouverts dans le flux, le focus porté au titre du geste et rendu au bouton d'origine.
 * Cas : `page-des-demandes.cas.md`; données : `donnees/page-des-demandes.json`.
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
  await simulerLesEquipesDesDemandes(page);
  await page.goto(chemin);
}

const vues = (page: Page) => page.getByRole('navigation', { name: DONNEES.vues.navigation });
const file = (page: Page) => page.getByRole('table', { name: DONNEES.file.legende });

test.describe('Page des demandes (E02)', () => {
  test('CE-574-01 à 04 — vues à leur adresse, file en tableau dite en mots, filtre par territoire', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote', '/demandes');

    await expect(page.getByRole('heading', { level: 1 })).toHaveText(DONNEES.titre);
    await expect(vues(page).getByRole('link')).toHaveText(DONNEES.vues.liens);
    await expect(vues(page).getByRole('link', { name: DONNEES.vues.liens[0] })).toHaveAttribute('aria-current', 'page');
    await expect(file(page).getByRole('columnheader')).toHaveText(DONNEES.file.colonnes);
    const urgente = file(page).getByRole('row').filter({ hasText: DONNEES.file.urgente });
    for (const mot of DONNEES.file.mots) {
      await expect(urgente).toContainText(mot);
    }
    await expect(page.getByRole('status').filter({ hasText: DONNEES.file.resultat })).toBeVisible();
    await verifierLEtat(page, 'Demandes — file');

    await page.getByRole('button', { name: 'Urgentes (1)' }).click();
    await expect(page.getByRole('button', { name: 'Urgentes (1)' })).toHaveAttribute('aria-pressed', 'true');
    await expect(page.getByRole('table', { name: DONNEES.file.legendeUrgentes }).getByRole('row')).toHaveCount(2);
    await page.getByRole('button', { name: 'Toutes (2)' }).click();

    const requete = page.waitForRequest((r) => new URL(r.url()).searchParams.get('territoire') === DONNEES.territoires.est.code);
    await page.getByLabel(DONNEES.territoires.etiquette, { exact: true }).selectOption({ label: DONNEES.territoires.est.libelle });
    await requete;
    await expect(page.getByRole('status').filter({ hasText: DONNEES.file.resultatTerritoire })).toBeVisible();
    await expect(file(page).getByRole('row').filter({ hasText: DONNEES.file.suivie })).toHaveCount(0);

    await page.getByLabel(DONNEES.territoires.etiquette, { exact: true }).selectOption({ label: DONNEES.territoires.ouest.libelle });
    await expect(page.getByText(DONNEES.file.aucune)).toBeVisible();
    await verifierLEtat(page, 'Demandes — file filtrée sans résultat');
  });

  test('CE-574-05 à 07 — réception dans le flux, registre d’abord, territoire choisi, focus rendu', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote', '/demandes');
    const recevoir = page.getByRole('button', { name: DONNEES.reception.bouton });

    await recevoir.click();
    await expect(recevoir).toHaveAttribute('aria-expanded', 'true');
    await expect(page.getByLabel(DONNEES.reception.nom)).toBeFocused();
    await verifierLEtat(page, 'Demandes — réception ouverte');
    await page.getByRole('button', { name: 'Annuler', exact: true }).click();
    await expect(recevoir).toBeFocused();

    await recevoir.click();
    await page.getByLabel(DONNEES.reception.nom).fill(DONNEES.reception.inconnu);
    await page.getByRole('button', { name: "Chercher l'usager" }).click();
    await expect(page.getByText(DONNEES.reception.aucunUsager)).toBeVisible();
    await expect(page.getByRole('link', { name: DONNEES.reception.lienRegistre })).toHaveAttribute('href', '/registre-usagers');
    await verifierLEtat(page, 'Demandes — usager absent du registre');

    await page.getByLabel(DONNEES.reception.nom).fill(DONNEES.reception.cherche);
    await page.getByRole('button', { name: "Chercher l'usager" }).click();
    await expect(page.getByLabel('Usager', { exact: true })).not.toHaveValue('');
    await page.getByLabel('Service demandé').selectOption({ label: DONNEES.reception.service });
    await page.getByLabel('Provenance').selectOption({ label: DONNEES.reception.provenance });
    await page.getByLabel('Priorité', { exact: true }).selectOption({ label: DONNEES.reception.priorite });
    await page.getByLabel('Équipe qui la prend').selectOption({ label: DONNEES.reception.equipe });
    await page.getByLabel(/^Territoire \(facultatif/).selectOption({ label: DONNEES.territoires.est.libelle });
    await page.getByLabel('Objet de la demande').fill(DONNEES.reception.objet);
    await page.getByRole('button', { name: 'Enregistrer la demande' }).click();

    await expect(page.getByText(DONNEES.reception.recue).first()).toBeVisible();
    await expect(recevoir).toBeFocused();
    await expect(page.getByRole('button', { name: 'Toutes (3)' })).toBeVisible();
  });

  test('CE-574-08 à 10 — listes d’attente et orientations, vues de la même page; l’ancienne adresse y mène', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote', DONNEES.listes.ancienne);
    await expect(page).toHaveURL(new RegExp(`${DONNEES.listes.adresse}$`));
    await expect(page).toHaveTitle(DONNEES.listes.titreOnglet);
    await expect(page.getByRole('heading', { level: 1 })).toHaveCount(1);
    await expect(vues(page).getByRole('link', { name: DONNEES.vues.liens[1] })).toHaveAttribute('aria-current', 'page');
    await page.getByLabel('Service', { exact: true }).selectOption({ label: DONNEES.listes.service });
    await expect(page.getByText(DONNEES.listes.attente)).toBeVisible();
    await verifierLEtat(page, 'Demandes — listes d’attente');

    await vues(page).getByRole('link', { name: DONNEES.vues.liens[2] }).click();
    await expect(page).toHaveURL(new RegExp(`${DONNEES.orientations.adresse}$`));
    await expect(page.getByText(DONNEES.orientations.vide)).toBeVisible();
    await verifierLEtat(page, 'Demandes — orientations à traiter');
  });

  test('CE-574-15 — l’inscription reçoit et lit les listes, sans orientations ni gestes de traitement', async ({ page }) => {
    await ouvrir(page, 'inscription', '/demandes');
    await expect(page.getByRole('button', { name: DONNEES.reception.bouton })).toBeVisible();
    await expect(vues(page).getByRole('link')).toHaveText(DONNEES.vues.inscription);
    await file(page).getByRole('link', { name: DONNEES.file.urgente }).click();
    await expect(page.getByRole('toolbar', { name: DONNEES.demande.barre })).toHaveCount(0);
  });
});

test.describe('Demande traitée dans le flux (E03)', () => {
  test('CE-574-11 à 14 — pastilles en mots, geste dans le flux, focus porté puis rendu, autres gestes, historique', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote', '/demandes');
    await file(page).getByRole('link', { name: DONNEES.file.urgente }).click();

    // Un seul fil d'Ariane, celui de la coquille (US-568) : la page n'en ajoute pas un second.
    await expect(page.getByRole('navigation', { name: /^Fil d['’]Ariane$/ })).toHaveCount(1);
    await expect(page.getByRole('navigation', { name: 'Fil d’Ariane' }).locator('[aria-current="page"]')).toHaveText(DONNEES.demande.fil);
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(DONNEES.demande.titre);
    await expect(page.getByRole('list', { name: 'Situation de la demande' }).getByRole('listitem')).toHaveText(DONNEES.demande.pastilles);
    const barre = page.getByRole('toolbar', { name: DONNEES.demande.barre });
    await expect(barre).toBeVisible();
    await verifierLEtat(page, 'Demande — lecture');

    const assigner = barre.getByRole('button', { name: DONNEES.demande.assigner });
    await assigner.click();
    await expect(page.getByRole('heading', { level: 2, name: DONNEES.demande.assigner })).toBeFocused();
    await verifierLEtat(page, 'Demande — geste ouvert');
    await page.locator('#panneau-du-geste').getByRole('button', { name: 'Annuler' }).click();
    await expect(assigner).toBeFocused();

    await barre.getByRole('button', { name: DONNEES.demande.autresGestes }).click();
    await verifierLEtat(page, 'Demande — autres gestes dépliés');
    await page.locator('#autres-gestes').getByRole('button', { name: DONNEES.demande.suspendre }).click();
    await expect(page.getByLabel(DONNEES.demande.motifObligatoire)).toBeVisible();
    await page.getByLabel(DONNEES.demande.motifObligatoire).fill(DONNEES.demande.motif);
    await page.getByRole('button', { name: 'Confirmer', exact: true }).click();
    await expect(page.getByText(DONNEES.demande.suspendue).first()).toBeVisible();
    await expect(page.getByRole('cell', { name: DONNEES.demande.motif })).toBeVisible();

    const deplier = page.getByRole('button', { name: /^Voir tout l'historique/ });
    if ((await deplier.count()) > 0) {
      await deplier.click();
      await expect(page.getByRole('button', { name: 'Voir les trois dernières lignes seulement' })).toHaveAttribute('aria-expanded', 'true');
    }
    await verifierLEtat(page, 'Demande — après le geste');
  });
});
