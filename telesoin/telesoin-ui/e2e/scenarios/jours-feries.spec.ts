import { Page, expect, test } from '@playwright/test';

import donnees from '../donnees/jours-feries.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import {
  LARGEURS,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * US-588 — Devis 14.1, 14.8 (ADR-0192) : l'exploitation tient les jours fériés du contrat, que le soutien et le
 * préavis des travaux sautent. Cas : `jours-feries.cas.md`.
 */

type JourFerie = (typeof donnees.jours)[number];

interface Demande {
  readonly methode: string;
  readonly adresse: string;
  readonly corps: unknown;
}

interface Simulation {
  readonly demandes: Demande[];
}

/** Une liste qui garde ce qu'on y inscrit et retire, comme le serveur; `refuser` rend le refus d'un jour en double. */
async function simulerLaListe(page: Page, options: { jours?: JourFerie[]; refuser?: boolean } = {}): Promise<Simulation> {
  const jours: JourFerie[] = [...(options.jours ?? donnees.jours)];
  const demandes: Demande[] = [];
  const vue = () => ({
    jours: [...jours].sort((a, b) => a.jour.localeCompare(b.jour)),
    aujourdHui: donnees.aujourdHui,
    couvertJusquAu: jours.length === 0 ? null : jours.map((jour) => jour.jour).sort().at(-1),
  });
  await page.route('**/api/exploitation/jours-feries**', async (route) => {
    const requete = route.request();
    const adresse = new URL(requete.url()).pathname;
    demandes.push({ methode: requete.method(), adresse, corps: requete.postDataJSON() });
    if (requete.method() === 'GET') {
      await route.fulfill({ json: vue() });
      return;
    }
    if (requete.method() === 'POST') {
      if (options.refuser) {
        await route.fulfill({ status: 422, contentType: 'application/problem+json', json: donnees.refusDejaInscrit });
        return;
      }
      const saisie = requete.postDataJSON() as { jour: string; libelle: string; libelleEnAnglais: string | null };
      const inscrit = { ...saisie, inscritPar: donnees.inscritPar, inscritA: '2027-06-01T14:00:00Z', retirable: true };
      jours.push(inscrit as JourFerie);
      await route.fulfill({ status: 201, json: inscrit });
      return;
    }
    const jour = adresse.split('/').at(-1);
    jours.splice(jours.findIndex((ligne) => ligne.jour === jour), 1);
    await route.fulfill({ status: 204 });
  });
  return { demandes };
}

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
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

async function ouvrir(page: Page, options: { jours?: JourFerie[]; refuser?: boolean } = {}): Promise<Simulation> {
  await seConnecter(page, 'exploitation');
  await simulerLApi(page);
  const simulation = await simulerLaListe(page, options);
  await page.goto('/exploitation/jours-feries');
  await expect(page.getByRole('heading', { name: 'Jours fériés du contrat', level: 1 })).toBeVisible();
  return simulation;
}

test.describe('Jours fériés du contrat (critères 14.1, 14.8)', () => {
  test('CE-E1 — l’exploitation trouve l’écran au menu et lit la liste', async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await simulerLaListe(page);
    await page.goto('/exploitation');
    const navigation = page.getByRole('navigation', { name: 'Navigation principale' });
    await navigation.getByRole('link', { name: 'Administration', exact: true }).click();
    await navigation.getByRole('link', { name: /Jours fériés du contrat/ }).click();
    await expect(page).toHaveURL(/\/exploitation\/jours-feries$/);
    await expect(page.getByRole('heading', { name: 'Jours fériés du contrat', level: 1 })).toBeVisible();

    await expect(page.getByText(/La liste porte jusqu’au 25 décembre 2027\./)).toBeVisible();
    const liste = page.getByRole('region', { name: 'Jours inscrits' });
    await expect(liste.locator('tbody tr')).toHaveCount(4);
    await expect(liste.locator('tbody tr').first()).toContainText('Passé');
    await expect(liste.locator('tbody tr').first().getByRole('button')).toHaveCount(0);
    await expect(liste.getByRole('button', { name: /^Retirer le / })).toHaveCount(3);
    await expect(page.getByLabel('Jour', { exact: true })).toHaveAttribute('min', '2027-06-02');
    await verifierLEtat(page, 'Jours fériés du contrat — liste');
  });

  test('CE-E2 — un jour inscrit s’ajoute à la liste et la prolonge', async ({ page }) => {
    const { demandes } = await ouvrir(page);
    await page.getByLabel('Jour', { exact: true }).fill(donnees.saisie.jour);
    await page.getByLabel('Nom', { exact: true }).fill(donnees.saisie.libelle);
    await page.getByLabel('Nom en anglais (facultatif)').fill(donnees.saisie.libelleEnAnglais);
    await page.getByRole('button', { name: 'Inscrire', exact: true }).click();

    await expect(page.getByText('Jour férié inscrit').first()).toBeVisible();
    expect(demandes.find((demande) => demande.methode === 'POST')?.corps).toEqual(donnees.saisie);
    await expect(page.getByRole('region', { name: 'Jours inscrits' }).locator('tbody tr')).toHaveCount(5);
    await expect(page.getByText(/La liste porte jusqu’au 26 décembre 2027\./)).toBeVisible();
    await expect(page.getByLabel('Nom', { exact: true })).toHaveValue('');
    await verifierLEtat(page, 'Jours fériés du contrat — jour inscrit');
  });

  test('CE-E3 — un refus du serveur est affiché; la saisie reste en place', async ({ page }) => {
    await ouvrir(page, { refuser: true });
    await page.getByLabel('Jour', { exact: true }).fill('2027-12-25');
    await page.getByLabel('Nom', { exact: true }).fill('Noël');
    await page.getByRole('button', { name: 'Inscrire', exact: true }).click();

    await expect(page.getByText(donnees.refusDejaInscrit.detail).first()).toBeVisible();
    await expect(page.getByLabel('Nom', { exact: true })).toHaveValue('Noël');
    await expect(page.getByRole('region', { name: 'Jours inscrits' }).locator('tbody tr')).toHaveCount(4);
    await verifierLEtat(page, 'Jours fériés du contrat — refus affiché');
  });

  test('CE-E4 — un jour se retire après confirmation dans la ligne; « Garder » ne retire rien', async ({ page }) => {
    const { demandes } = await ouvrir(page);
    const liste = page.getByRole('region', { name: 'Jours inscrits' });
    const retirer = liste.getByRole('button', { name: /^Retirer le 1(er)? juillet 2027$/ });

    await retirer.click();
    await expect(retirer).toHaveAttribute('aria-expanded', 'true');
    await verifierLEtat(page, 'Jours fériés du contrat — confirmation du retrait ouverte');
    await page.getByRole('button', { name: 'Garder' }).click();
    await expect(page.getByRole('button', { name: 'Retirer le jour' })).toHaveCount(0);
    expect(demandes.filter((demande) => demande.methode === 'DELETE')).toEqual([]);

    await retirer.click();
    await page.getByRole('button', { name: 'Retirer le jour' }).click();

    await expect(page.getByText('Jour férié retiré').first()).toBeVisible();
    expect(demandes.find((demande) => demande.methode === 'DELETE')?.adresse).toBe('/api/exploitation/jours-feries/2027-07-01');
    await expect(liste.locator('tbody tr')).toHaveCount(3);
    await verifierLEtat(page, 'Jours fériés du contrat — jour retiré');
  });

  test('CE-E5 — une liste qui porte moins de six mois presse de la prolonger', async ({ page }) => {
    await ouvrir(page, { jours: donnees.jours.slice(0, 3) });
    await expect(page.getByText(/La liste ne porte que jusqu’au 1(er)? juillet 2027 : prolongez-la\./)).toBeVisible();
    await verifierLEtat(page, 'Jours fériés du contrat — liste courte');
  });
});
