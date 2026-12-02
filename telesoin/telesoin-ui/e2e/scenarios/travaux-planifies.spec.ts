import { Page, expect, test } from '@playwright/test';

import donnees from '../donnees/travaux-planifies.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import { verifierAucunElementColle } from '../librairie/espacements-et-focus';
import {
  LARGEURS,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * US-586 — Devis 14.8 (avis de 20 ou 30 jours ouvrables), 17.1 (7 jours civils, 4 h par mois exclues du calcul de
 * disponibilité), 13.8 (l'exploitation agit sur les locataires). Cas : `travaux-planifies.cas.md`.
 */

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    // L'écran porte ses cibles à 44 px; la coquille (fermeture d'une notification) garde le minimum AA de 24 px.
    await verifierLesCibles(page, `${ecran} — ${nom}`, 24);
    await verifierLesCiblesDeLEcran(page, `${ecran} — ${nom}`);
    await verifierAucunElementColle(page, `${ecran} — ${nom}`);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

/** Toute cible de l'écran lui-même (hors coquille) atteint 44 px de haut. */
async function verifierLesCiblesDeLEcran(page: Page, ecran: string): Promise<void> {
  const tropPetites = await page.locator('ts-travaux-planifies, ts-banniere-des-travaux').evaluateAll((hotes) => hotes
    .flatMap((hote) => [...hote.querySelectorAll('button, a[href], input, select, textarea')])
    .filter((element) => {
      const boite = element.getBoundingClientRect();
      return boite.width > 0 && boite.height > 0 && getComputedStyle(element).display !== 'inline' && boite.height < 44;
    })
    .map((element) => `${element.tagName.toLowerCase()}#${element.id} (${Math.round(element.getBoundingClientRect().height)} px)`));
  expect(tropPetites, `Cibles de l’écran sous 44 px sur « ${ecran} »`).toEqual([]);
}

/** Une heure locale dans « jours » jours, au format d'un champ « datetime-local ». */
function dans(jours: number, heure: string): string {
  const jour = new Date(Date.now() + jours * 86_400_000);
  const aaaa = jour.getFullYear();
  const mm = String(jour.getMonth() + 1).padStart(2, '0');
  const jj = String(jour.getDate()).padStart(2, '0');
  return `${aaaa}-${mm}-${jj}T${heure}`;
}

async function ouvrir(page: Page): Promise<void> {
  await seConnecter(page, 'exploitation');
  await simulerLApi(page);
  await page.goto('/exploitation/travaux-planifies');
  await expect(page.getByRole('heading', { name: 'Travaux planifiés', level: 1 })).toBeVisible();
  await expect(page.locator('li.ligne')).toHaveCount(2);
}

async function saisirUneFenetre(page: Page, jours: number, debut: string, fin: string): Promise<void> {
  await page.getByLabel('Début (heure locale)').fill(dans(jours, debut));
  await page.getByLabel('Fin (heure locale)').fill(dans(jours, fin));
  await page.getByLabel('Motif (ce qui sera indisponible, et pourquoi)').fill(donnees.nouvelleFenetre.motif);
}

test.describe('Travaux planifiés (US-586)', () => {
  test('CE-E1 — l’exploitation trouve l’écran au menu; règles, avis et établissements sans contact', async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation');
    const navigation = page.getByRole('navigation', { name: 'Navigation principale' });
    await navigation.getByRole('link', { name: 'Administration', exact: true }).click();
    await navigation.getByRole('link', { name: /Travaux planifiés/ }).click();
    await expect(page).toHaveURL(/\/exploitation\/travaux-planifies$/);
    await expect(page.getByRole('heading', { name: 'Travaux planifiés', level: 1 })).toBeVisible();

    const regles = page.getByRole('region', { name: 'Règles appliquées' });
    await expect(regles).toContainText('30 jours ouvrables');
    await expect(regles).toContainText('20 jours ouvrables');
    await expect(regles).toContainText('7 jours civils');
    await expect(regles).toContainText('240 minutes');
    const planifiee = page.locator('li.ligne').filter({ hasText: 'Planifiée' });
    await expect(planifiee).toContainText('Exclue du calcul');
    await expect(planifiee).toContainText('Avis : 4 remis, 0 non remis, 0 sans relais de courriel');
    await expect(planifiee).toContainText('Sans contact déclaré, donc non avisés : SQ-EST');
    await expect(planifiee.getByRole('button', { name: /Annuler la fenêtre du/ })).toBeVisible();
    await expect(page.locator('li.ligne').filter({ hasText: 'Annulée' }).getByRole('button')).toHaveCount(0);
    await verifierLEtat(page, 'Travaux planifiés — liste');
  });

  test('CE-E2 — une fenêtre annoncée à un établissement choisi s’ajoute à la liste', async ({ page }) => {
    await ouvrir(page);
    await saisirUneFenetre(page, 60, '02:00', '04:00');
    await page.getByLabel('Motif en anglais (facultatif)').fill(donnees.nouvelleFenetre.motifEnAnglais);
    await page.getByLabel('Établissements choisis').check();
    await page.getByRole('checkbox', { name: /^SQ-CN — / }).check();
    await verifierLEtat(page, 'Travaux planifiés — saisie');

    const envoi = page.waitForRequest((requete) => requete.method() === 'POST'
      && new URL(requete.url()).pathname.endsWith('/api/exploitation/travaux-planifies'));
    await page.getByRole('button', { name: 'Annoncer et aviser les établissements' }).click();
    const corps = (await envoi).postDataJSON();
    expect(corps).toMatchObject({
      environnement: 'PRODUCTION',
      touteLaPlateforme: false,
      etablissements: ['SQ-CN'],
      motif: donnees.nouvelleFenetre.motif,
      motifEnAnglais: donnees.nouvelleFenetre.motifEnAnglais,
      urgente: false,
      exclueDuCalcul: true,
    });
    expect(corps.debut).toMatch(/Z$/);
    await expect(page.getByText('Fenêtre annoncée : 3 avis remis').first()).toBeVisible();
    await expect(page.locator('li.ligne')).toHaveCount(3);
    await verifierLEtat(page, 'Travaux planifiés — fenêtre annoncée');
  });

  test('CE-E3 — des établissements choisis, mais aucun coché : rien n’est envoyé', async ({ page }) => {
    await ouvrir(page);
    await saisirUneFenetre(page, 60, '02:00', '04:00');
    await page.getByLabel('Établissements choisis').check();
    let envoye = false;
    page.on('request', (requete) => { envoye ||= requete.method() === 'POST'; });
    await page.getByRole('button', { name: 'Annoncer et aviser les établissements' }).click();
    await expect(page.getByRole('alert').filter({ hasText: 'Choisissez au moins un établissement' })).toBeVisible();
    expect(envoye).toBe(false);
    await verifierLEtat(page, 'Travaux planifiés — portée manquante');
  });

  test('CE-E4 — un avis trop tardif est refusé; la saisie demeure', async ({ page }) => {
    await ouvrir(page);
    await saisirUneFenetre(page, 5, '02:00', '03:00');
    await page.getByRole('button', { name: 'Annoncer et aviser les établissements' }).click();
    await expect(page.getByText(donnees.refusPreavis.detail).first()).toBeVisible();
    await expect(page.getByLabel('Motif (ce qui sera indisponible, et pourquoi)')).toHaveValue(donnees.nouvelleFenetre.motif);
    await verifierLEtat(page, 'Travaux planifiés — avis trop tardif');
  });

  test('CE-E5 — une fenêtre exclue qui dépasse 4 h dans le mois est refusée', async ({ page }) => {
    await ouvrir(page);
    await saisirUneFenetre(page, 60, '01:00', '06:00');
    await page.getByRole('button', { name: 'Annoncer et aviser les établissements' }).click();
    await expect(page.getByText(donnees.refusPlafond.detail).first()).toBeVisible();
    await expect(page.locator('li.ligne')).toHaveCount(2);
    await verifierLEtat(page, 'Travaux planifiés — plafond mensuel');
  });

  test('CE-E6 — annuler se confirme dans le flux, puis la fenêtre est relue annulée', async ({ page }) => {
    await ouvrir(page);
    const planifiee = page.locator('li.ligne').filter({ hasText: 'Planifiée' });
    await planifiee.getByRole('button', { name: /Annuler la fenêtre du/ }).click();
    await expect(planifiee.locator('ts-saisie-dans-le-flux')).toBeVisible();
    await verifierLEtat(page, 'Travaux planifiés — confirmation d’annulation');

    const annulation = page.waitForRequest((requete) => requete.method() === 'POST' && requete.url().endsWith('/annulation'));
    await planifiee.getByRole('button', { name: 'Annuler la fenêtre', exact: true }).click();
    await annulation;
    await expect(page.getByText('Fenêtre annulée :').first()).toBeVisible();
    await expect(page.locator('li.ligne').filter({ hasText: 'Planifiée' })).toHaveCount(0);
    await expect(page.getByRole('button', { name: /Annuler la fenêtre du/ })).toHaveCount(0);
    await verifierLEtat(page, 'Travaux planifiés — fenêtre annulée');
  });

  test('CE-E7 — les exclusions du mois, par environnement', async ({ page }) => {
    await ouvrir(page);
    const exclusions = page.getByRole('region', { name: 'Exclusions du mois' });
    await exclusions.getByLabel('Environnement').selectOption('PRODUCTION');
    await exclusions.getByLabel('Mois').fill('2027-03');
    await exclusions.getByRole('button', { name: 'Afficher' }).click();
    await expect(exclusions).toContainText('2027-03 : 120 min exclues sur 240 permises (Production)');
    await expect(exclusions).toContainText(': 120 min dans le mois');
    await verifierLEtat(page, 'Travaux planifiés — exclusions du mois');

    await exclusions.getByLabel('Environnement').selectOption('ESSAI_ET_FORMATION');
    await exclusions.getByRole('button', { name: 'Afficher' }).click();
    await expect(exclusions).toContainText('Aucune fenêtre exclue ce mois-ci.');
  });

  test('CE-E8 — l’intervenante voit les travaux qui touchent son établissement en bandeau', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.route('**/api/travaux-annonces', (route) => route.fulfill({ json: donnees.annonces }));
    await page.goto('/accueil');
    const bandeau = page.getByRole('status').filter({ hasText: 'Travaux planifiés' });
    await expect(bandeau).toBeVisible();
    await expect(bandeau).toContainText(donnees.annonces[0]!.motif);
    await verifierLEtat(page, 'Accueil — bandeau des travaux planifiés');
  });
});
