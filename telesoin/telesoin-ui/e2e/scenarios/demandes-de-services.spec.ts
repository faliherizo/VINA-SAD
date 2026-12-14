import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import { DEMANDE_SUIVIE, DEMANDE_URGENTE, simulerLesEquipesDesDemandes } from '../librairie/demandes-simulees';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Lot C1 — critères 2.1 à 2.5 du Devis (ADR-0029) : file de travail filtrable et comptée, réception
 * d'une demande, gestes du cycle de vie avec motif, assignation, orientation vers une autre équipe et
 * sa réponse, listes d'attente par service avec l'historique des priorités.
 *
 * <p>Chaque écran est éprouvé dans chacun de ses états (file, réception ouverte, geste ouvert, réponse
 * ouverte, priorité ouverte, historique déplié) : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA),
 * aucun débordement ni recouvrement, cibles d'au moins 44 px, aux quatre largeurs de référence.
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
  await simulerLesEquipesDesDemandes(page);
  await page.goto(chemin);
}

/**
 * Les messages de confirmation appartiennent à la coquille, éprouvée par ses propres scénarios : on
 * les ferme avant de mesurer l'écran.
 *
 * <p>Un message peut aussi se retirer seul entre le décompte et le clic : le clic est donc borné, et
 * son échec n'est pas une erreur — c'est le décompte suivant qui dit s'il en reste.
 */
async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  while ((await fermer.count()) > 0) {
    await fermer.first().click({ timeout: 2_000 }).catch(() => undefined);
  }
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

test.describe('File de travail (critère 2.1)', () => {
  test('compte chaque catégorie, range l’urgente en tête et filtre par catégorie', async ({ page }) => {
    await ouvrir(page, 'intervenant', '/demandes');
    // Depuis US-574, la file est un tableau, sa légende nommant la catégorie affichée.
    const demandes = page.getByRole('table', { name: /^Demandes — / }).locator('tbody tr');

    await expect(page.getByRole('button', { name: 'Toutes (2)' })).toHaveAttribute('aria-pressed', 'true');
    await expect(page.getByRole('button', { name: 'Urgentes (1)' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Échues (1)' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Incomplètes (1)' })).toBeVisible();
    await expect(demandes.first()).toContainText('Boucher, Sophie');
    await expect(demandes.first()).toContainText('échue');
    await verifierLEtat(page, 'Demandes — file');

    await page.getByRole('button', { name: 'Assignées (1)' }).click();
    await expect(demandes).toHaveCount(1);
    await expect(demandes).toContainText('Gagnon, Robert');
    await page.getByRole('button', { name: 'En attente (0)' }).click();
    await expect(page.getByText('Aucune demande dans cette catégorie.')).toBeVisible();
  });

  test('reçoit une demande au nom d’un usager du registre', async ({ page }) => {
    await ouvrir(page, 'intervenant', '/demandes');
    await page.getByRole('button', { name: 'Recevoir une demande' }).click();
    await expect(page.getByRole('heading', { name: 'Recevoir une demande', level: 2 })).toBeVisible();
    await verifierLEtat(page, 'Demandes — réception');

    await page.getByLabel("Nom de l'usager").fill('Bou');
    await page.getByRole('button', { name: "Chercher l'usager" }).click();
    await expect(page.getByLabel('Usager', { exact: true })).toHaveValue(/9629ae7d/);
    await page.getByLabel('Service demandé').selectOption({ label: 'Soins infirmiers' });
    await page.getByLabel('Provenance').selectOption({ label: 'Médecin' });
    await page.getByLabel('Priorité').selectOption({ label: 'Prioritaire' });
    await page.getByLabel('Équipe qui la prend').selectOption({ label: 'Soutien à domicile Est' });
    await page.getByLabel('Objet de la demande').fill('Suivi de la glycémie après hospitalisation.');
    await page.getByRole('button', { name: 'Enregistrer la demande' }).click();

    await expect(page.getByText('Demande de Boucher, Sophie reçue.').first()).toBeVisible();
    await expect(page.getByRole('button', { name: 'Toutes (3)' })).toBeVisible();
  });

  test('l’inscription reçoit et lit, sans traiter', async ({ page }) => {
    await ouvrir(page, 'inscription', `/demandes/${DEMANDE_URGENTE}`);
    await expect(page.getByRole('heading', { level: 1, name: 'Demande — Boucher, Sophie' })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Traiter la demande' })).toHaveCount(0);
    await page.goto('/demandes');
    await expect(page.getByRole('button', { name: 'Recevoir une demande' })).toBeVisible();
  });
});

test.describe('Traitement d’une demande (critères 2.2 et 2.3)', () => {
  test('prend en charge, exige un motif pour suspendre, assigne, et l’historique le garde', async ({ page }) => {
    await ouvrir(page, 'intervenant', `/demandes/${DEMANDE_URGENTE}`);
    await expect(page.getByRole('heading', { level: 1, name: 'Demande — Boucher, Sophie' })).toBeVisible();
    await expect(page.getByText('Ordonnance de soins de plaie')).toBeVisible();
    await verifierLEtat(page, 'Demande — lecture');

    // Depuis US-574 (maquette E03), les gestes se font dans le flux : la transition principale et l'assignation en
    // tête de la barre, les autres transitions sous « Autres gestes »; le motif se dit facultatif ou obligatoire.
    const barre = page.getByRole('toolbar', { name: 'Traiter la demande' });
    await barre.getByRole('button', { name: 'Prendre en charge' }).click();
    await expect(page.getByLabel('Motif (facultatif)')).toBeVisible();
    await verifierLEtat(page, 'Demande — geste ouvert');
    await page.getByRole('button', { name: 'Confirmer', exact: true }).click();
    await expect(page.getByText('« Prendre en charge » enregistré.').first()).toBeVisible();
    await expect(page.getByRole('cell', { name: 'Prendre en charge' })).toBeVisible();
    // Signalé le 2026-12-14 : une lecture facultative refusée (répertoire, équipes) annonçait « Opération refusée ».
    await expect(page.getByText('Opération refusée')).toHaveCount(0);

    await barre.getByRole('button', { name: 'Autres gestes' }).click();
    await page.locator('#autres-gestes').getByRole('button', { name: 'Suspendre' }).click();
    await page.getByRole('button', { name: 'Confirmer', exact: true }).click();
    await expect(page.getByText(/« Suspendre » exige un motif/).first()).toBeVisible();
    await page.getByLabel('Motif (obligatoire)').fill('Hospitalisation de l’usagère');
    await page.getByRole('button', { name: 'Confirmer', exact: true }).click();
    await expect(page.getByRole('cell', { name: 'Hospitalisation de l’usagère' })).toBeVisible();

    await barre.getByRole('button', { name: 'Assigner' }).click();
    await page.getByLabel("Intervenant de l'équipe").selectOption('dr.gagnon');
    await page.getByRole('button', { name: 'Confirmer', exact: true }).click();
    await expect(page.getByText('Assignation enregistrée.').first()).toBeVisible();
    await expect(page.getByRole('list', { name: 'Situation de la demande' })).toContainText('dr.gagnon');
    await expect(page.getByRole('table', { name: 'Jalons et délais' })).toContainText('Première assignation');
  });

  test('déclare la première intervention et affiche les délais depuis la réception', async ({ page }) => {
    await ouvrir(page, 'pilote', `/demandes/${DEMANDE_SUIVIE}`);
    await expect(page.getByRole('heading', { name: 'Jalons et délais' })).toBeVisible();
    // Depuis US-574, les jalons se lisent dans un tableau : jalon, date, délai depuis la réception.
    await expect(page.getByRole('table', { name: 'Jalons et délais' })).toContainText('1 j 16 h');
    await expect(page.getByRole('button', { name: 'Première intervention' })).toHaveCount(0);
  });
});

test.describe('Orientation (critère 2.4)', () => {
  test('oriente vers une autre équipe, qui l’accepte : la demande lui est confiée', async ({ page }) => {
    await ouvrir(page, 'intervenant', `/demandes/${DEMANDE_URGENTE}`);
    await page.getByRole('button', { name: 'Orienter' }).click();
    await page.getByLabel('Équipe destinataire').selectOption({ label: 'Soutien à domicile Est' });
    await page.getByLabel('Motif').fill('Réside dans le secteur Est');
    await page.getByRole('button', { name: 'Confirmer', exact: true }).click();
    await expect(page.getByText('Proposée — vers Soutien à domicile Est')).toBeVisible();

    await page.getByLabel('Commentaire', { exact: true }).fill('Visite possible jeudi');
    await page.getByRole('button', { name: 'Commenter' }).click();
    await expect(page.getByRole('list', { name: /Commentaires sur l’orientation/ })).toContainText('Visite possible jeudi');

    await page.getByRole('button', { name: 'Refuser l’orientation vers Soutien à domicile Est' }).click();
    await verifierLEtat(page, 'Demande — réponse à une orientation');
    await page.getByRole('button', { name: 'Annuler', exact: true }).click();
    await page.getByRole('button', { name: 'Accepter l’orientation vers Soutien à domicile Est' }).click();
    await page.getByRole('button', { name: 'Confirmer la réponse' }).click();
    await expect(page.getByText('Acceptée — vers Soutien à domicile Est')).toBeVisible();
    await expect(page.locator('.proprietes').first()).toContainText('Soutien à domicile Est');
    await expect(page.getByRole('cell', { name: 'Orientation acceptée' })).toBeVisible();
  });
});

test.describe('Listes d’attente (critère 2.5)', () => {
  test('liste par service, change la priorité avec motif, montre l’historique et sort de la liste', async ({ page }) => {
    await ouvrir(page, 'pilote', '/listes-d-attente');
    await expect(page.getByText("Choisissez un service pour voir sa liste d'attente.")).toBeVisible();
    await page.getByLabel('Service', { exact: true }).selectOption({ label: 'Soins infirmiers' });
    const liste = page.getByRole('list', { name: 'Inscriptions en attente' });
    await expect(liste).toContainText('Gagnon, Robert');
    await expect(liste).toContainText("12 jour(s) d'attente");
    await verifierLEtat(page, 'Listes d’attente — liste');

    await page.getByRole('button', { name: 'Changer la priorité de Gagnon, Robert' }).click();
    await verifierLEtat(page, 'Listes d’attente — priorité ouverte');
    await page.getByLabel('Nouvelle priorité').selectOption({ label: 'Urgente' });
    await page.getByRole('button', { name: 'Enregistrer la priorité' }).click();
    await expect(page.getByText(/exige un motif/).first()).toBeVisible();
    await page.getByLabel('Motif', { exact: true }).fill('Proche aidant épuisé');
    await page.getByRole('button', { name: 'Enregistrer la priorité' }).click();
    await expect(liste).toContainText('Urgente');

    await page.getByRole('button', { name: 'Historique des priorités de Gagnon, Robert' }).click();
    const historique = page.getByRole('list', { name: 'Historique des priorités de Gagnon, Robert' });
    await expect(historique).toContainText('Inscription à Régulière');
    await expect(historique).toContainText('Régulière → Urgente');
    await verifierLEtat(page, 'Listes d’attente — historique');

    await page.getByRole('button', { name: 'Sortir Gagnon, Robert de la liste' }).click();
    await page.getByLabel('Motif de la sortie').fill('Prise en charge');
    await page.getByRole('button', { name: 'Confirmer la sortie' }).click();
    await expect(page.getByText("Aucune demande n'attend pour ce service.")).toBeVisible();
  });
});
