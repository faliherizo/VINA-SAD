import { Locator, Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import { EQUIPE_SAD, INTERVENANTE } from '../librairie/horaires-simules';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Lot E1 — critère 5.1 du Devis (ADR-0033) : son horaire et sa semaine, déclarer et annuler une absence;
 * la semaine d'une équipe, une liste par jour; fixer une version datée de l'horaire type, prévoir une
 * exception, et voir la rétroactivité refusée.
 *
 * <p>Chaque écran est éprouvé dans chacun de ses états (semaine, déclaration ouverte, annulation ouverte,
 * version ouverte, exception ouverte, absence ouverte) : axe-core sans violation (SGQRI 008 3.0 / WCAG
 * 2.2 AA), aucun débordement ni recouvrement, cibles d'au moins 44 px, aux quatre largeurs de référence.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

async function ouvrir(page: Page, compte: NomDeCompte, chemin: string): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.goto(chemin);
}

/**
 * Les messages de confirmation appartiennent à la coquille, éprouvée par ses propres scénarios : on les
 * ferme avant de mesurer l'écran. Un message qui s'efface de lui-même pendant le clic n'est pas une
 * erreur : on recompte, au plus quelques fois.
 */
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
    await verifierLesCibles(page, `${ecran} — ${nom}`, 44);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

/** Les jours de la semaine : les entrées titrées du calendrier, non les plages qu'elles contiennent (ADR-0199). */
const joursDe = (liste: Locator): Locator =>
  liste.getByRole('listitem').filter({ has: liste.page().getByRole('heading', { level: 3 }) });

test.describe('Mon horaire (critère 5.1)', () => {
  test('montre la semaine jour par jour, statut écrit, et l’absence partielle', async ({ page }) => {
    await ouvrir(page, 'intervenant', '/mon-horaire');
    const jours = page.getByRole('list', { name: 'Mes jours de la semaine' });

    await expect(page.getByRole('heading', { name: 'Semaine du 2026-11-23' })).toBeVisible();
    await expect(joursDe(jours)).toHaveCount(7);
    await expect(joursDe(jours).nth(0)).toContainText('Disponible');
    await expect(joursDe(jours).nth(1)).toContainText('Disponible en partie');
    // Sur la grille, l'absence partielle tient à son heure : ses heures en tête de bloc, son type dessous.
    await expect(joursDe(jours).nth(1).getByRole('listitem').filter({ hasText: 'Absence (Formation)' }))
      .toContainText(/13:00.*15:00/);
    await expect(joursDe(jours).nth(5)).toContainText('Aucun quart prévu');
    await expect(page.getByText('Heures prévues : 37 h 30 · heures disponibles : 35 h 30')).toBeVisible();
    await expect(page.getByText(/Port d.attache : CLSC de Charlesbourg/)).toBeVisible();
    await verifierLEtat(page, 'Mon horaire — semaine');

    await page.getByRole('button', { name: 'Semaine suivante' }).click();
    await expect(page.getByRole('heading', { name: 'Semaine du 2026-11-30' })).toBeVisible();
    await page.getByRole('button', { name: 'Cette semaine' }).click();
    await expect(page.getByRole('heading', { name: 'Semaine du 2026-11-23' })).toBeVisible();
  });

  test('déclare une journée d’absence, refuse le chevauchement, puis annule avec un motif', async ({ page }) => {
    await ouvrir(page, 'intervenant', '/mon-horaire');
    // La commande ne touche pas la liste qui la suit : un écart d'au moins 8 px les sépare.
    const commande = await page.getByRole('button', { name: 'Déclarer une absence' }).boundingBox();
    const absences = await page.getByRole('list', { name: 'Mes absences' }).boundingBox();
    expect(absences!.y - (commande!.y + commande!.height)).toBeGreaterThanOrEqual(8);
    await page.getByRole('button', { name: 'Déclarer une absence' }).click();
    await verifierLEtat(page, 'Mon horaire — déclaration ouverte');

    await page.getByLabel('Type d\'absence').selectOption({ label: 'Maladie' });
    await page.getByLabel('Du', { exact: true }).fill('2026-11-25');
    await page.getByLabel('Au', { exact: true }).fill('2026-11-25');
    await page.getByRole('button', { name: 'Déclarer l\'absence' }).click();
    const jours = page.getByRole('list', { name: 'Mes jours de la semaine' });
    await expect(joursDe(jours).nth(2)).toContainText('Absent');
    await expect(page.getByRole('list', { name: 'Mes absences' })).toContainText('Maladie');

    await page.getByRole('button', { name: 'Déclarer une absence' }).click();
    await page.getByLabel('Type d\'absence').selectOption({ label: 'Autre' });
    await page.getByLabel('Du', { exact: true }).fill('2026-11-25');
    await page.getByLabel('Au', { exact: true }).fill('2026-11-25');
    await page.getByRole('button', { name: 'Déclarer l\'absence' }).click();
    await expect(page.getByText(/couvre déjà une partie de cette période/)).toBeVisible();
    await page.getByRole('button', { name: 'Annuler', exact: true }).first().click();

    await page.getByRole('button', { name: /Annuler l’absence Formation/ }).click();
    await verifierLEtat(page, 'Mon horaire — annulation ouverte');
    await page.getByLabel('Motif de l\'annulation').fill('Formation reportée');
    await page.getByRole('button', { name: 'Confirmer l\'annulation' }).click();
    await expect(page.getByRole('list', { name: 'Mes absences' })).toContainText('Formation — Annulée');
    await expect(joursDe(jours).nth(1)).toContainText('Disponible');
    await expect(joursDe(jours).nth(1)).not.toContainText('Disponible en partie');
  });
});

test.describe('Disponibilités de l’équipe (critère 5.1)', () => {
  test('une liste par jour, chaque membre avec son statut écrit', async ({ page }) => {
    await ouvrir(page, 'pilote', '/disponibilites-de-l-equipe');
    await expect(page.getByText('Choisissez une équipe pour voir sa semaine.')).toBeVisible();
    await verifierLEtat(page, 'Disponibilités de l’équipe — sans équipe');

    await page.getByRole('combobox', { name: 'Équipe' }).selectOption(EQUIPE_SAD);
    const jours = page.getByRole('list', { name: 'Jours de la semaine de Soutien à domicile Est' });
    await expect(jours.getByRole('listitem').filter({ has: page.getByRole('heading', { level: 3 }) })).toHaveCount(7);
    const mardi = page.getByRole('list', { name: 'Membres, mardi 24 novembre' });
    await expect(mardi.getByRole('listitem').filter({ hasText: INTERVENANTE })).toContainText('Disponible en partie');
    await expect(page.getByRole('heading', { name: 'samedi 28 novembre — 0 disponible(s) sur 2' })).toBeVisible();
    await verifierLEtat(page, 'Disponibilités de l’équipe — semaine');

    await page.getByRole('button', { name: 'Semaine précédente' }).click();
    await expect(page.getByText('Du 2026-11-16 au 2026-11-22', { exact: false })).toBeVisible();
  });
});

test.describe('Gestion des horaires (critère 5.1)', () => {
  test('fixe une version datée, refuse la rétroactivité, prévoit une exception et une absence', async ({ page }) => {
    await ouvrir(page, 'pilote', '/horaires');
    await expect(page.getByText('Choisissez un intervenant pour gérer son horaire.')).toBeVisible();
    await verifierLEtat(page, 'Gestion des horaires — sans intervenant');

    await page.getByRole('combobox', { name: 'Intervenant' }).selectOption(INTERVENANTE);
    await expect(page.getByText(/port d'attache :\s+CLSC de Charlesbourg/)).toBeVisible();
    await expect(page.getByRole('list', { name: 'Versions de l\'horaire' })).toContainText('Version 1 — En vigueur');
    await verifierLEtat(page, 'Gestion des horaires — intervenant choisi');

    await page.getByRole('button', { name: 'Nouvelle version de l\'horaire' }).click();
    await expect(page.getByRole('group', { name: 'Quart 1' })).toBeVisible();
    await verifierLEtat(page, 'Gestion des horaires — version ouverte');
    await page.getByLabel('À compter du').fill('2026-11-01');
    await page.getByRole('button', { name: 'Enregistrer la version' }).click();
    await expect(page.getByText(/ne s’applique pas rétroactivement/)).toBeVisible();

    await page.getByLabel('À compter du').fill('2026-11-30');
    await page.getByRole('button', { name: 'Ajouter un quart' }).click();
    const quart = page.getByRole('group', { name: 'Quart 6' });
    await quart.getByLabel('Jour').selectOption('SUNDAY');
    await quart.getByLabel('Début', { exact: true }).fill('22:00');
    await quart.getByLabel('Fin (plus tôt que le début : le lendemain)').fill('06:00');
    await page.getByRole('button', { name: 'Enregistrer la version' }).click();
    await expect(page.getByRole('list', { name: 'Versions de l\'horaire' })).toContainText('Version 2 — À venir');
    await expect(page.getByRole('list', { name: 'Versions de l\'horaire' })).toContainText('dimanche : 22:00 – 06:00 (lendemain)');

    await page.getByRole('button', { name: 'Prévoir une exception' }).click();
    await verifierLEtat(page, 'Gestion des horaires — exception ouverte');
    await page.getByLabel('Jour', { exact: true }).fill('2026-11-27');
    await page.getByLabel('Motif', { exact: true }).fill('Échange de quart');
    await page.getByRole('button', { name: 'Enregistrer l\'exception' }).click();
    await expect(page.getByRole('list', { name: 'Exceptions' })).toContainText('Jour non travaillé · Échange de quart');
    await expect(joursDe(page.getByRole('list', { name: `Semaine de ${INTERVENANTE}` })).nth(4))
      .toContainText('Aucun quart prévu');

    await page.getByRole('button', { name: 'Déclarer une absence' }).click();
    await verifierLEtat(page, 'Gestion des horaires — absence ouverte');
    await page.getByLabel('Type d\'absence').selectOption({ label: 'Vacances' });
    await page.getByLabel('Du', { exact: true }).fill('2026-11-26');
    await page.getByLabel('Au', { exact: true }).fill('2026-11-26');
    await page.getByRole('button', { name: 'Déclarer l\'absence' }).click();
    await expect(page.getByRole('list', { name: 'Absences' })).toContainText('Vacances');
    await expect(page.getByRole('list', { name: 'Absences' })).toContainText('déclarée par pilote.clinique');

    await page.getByRole('button', { name: 'Annuler l’exception du 2026-11-27' }).click();
    await verifierLEtat(page, 'Gestion des horaires — annulation ouverte');
    await page.getByLabel('Motif de l\'annulation').fill('Échange annulé');
    await page.getByRole('button', { name: 'Confirmer l\'annulation' }).click();
    await expect(page.getByRole('list', { name: 'Exceptions' })).toContainText('Exception du 2026-11-27 — Annulée');
  });
});
