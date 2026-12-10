import { Page, expect, test } from '@playwright/test';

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
 * Lot K1 — critères 11.2 à 11.4 du Devis (ADR-0034) : rapport filtré et trié par des en-têtes accessibles,
 * détail nominatif d'une ligne, vues enregistrées et partagées, dictionnaire de données consultable et
 * téléchargeable, dictionnaire des interventions et des services avec ses correspondances datées.
 *
 * <p>Chaque écran est éprouvé dans chacun de ses états (tableau trié, filtré, vide après filtre, détail
 * ouvert, vue enregistrée, table du dictionnaire ouverte, formulaires de définition et de correspondance
 * ouverts) : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement ni recouvrement,
 * cibles d'au moins 44 px, aux quatre largeurs de référence.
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

/** Les messages de confirmation appartiennent à la coquille, éprouvée ailleurs : on les ferme avant de mesurer. */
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

async function produireLesDelais(page: Page): Promise<void> {
  await ouvrir(page, 'pilote', '/rapports');
  await page.getByRole('button', { name: /Délais des demandes de services/ }).click();
  await expect(page.getByRole('region', { name: 'Résultat du rapport' })).toBeVisible();
}

function lignes(page: Page) {
  return page.getByRole('region', { name: 'Tableau : Délais des demandes de services' }).locator('tbody tr');
}

test.describe('Filtres et tri (critère 11.2)', () => {
  test('trie par un en-tête qui annonce son état, puis dans l’autre sens', async ({ page }) => {
    await produireLesDelais(page);
    const entete = page.getByRole('columnheader', { name: 'mediane_heures' });
    await expect(entete).toHaveAttribute('aria-sort', 'none');
    await verifierLEtat(page, 'Rapports — tableau');

    await entete.getByRole('button').click();
    await expect(entete).toHaveAttribute('aria-sort', 'ascending');
    await expect(lignes(page).first()).toContainText('4.0');
    await entete.getByRole('button').click();
    await expect(entete).toHaveAttribute('aria-sort', 'descending');
    await expect(lignes(page).first()).toContainText('30.5');
    await expect(page.getByRole('link', { name: /Exporter en CSV/ })).toHaveAttribute('href',
      /tri=mediane_heures&sens=DECROISSANT/);
    await verifierLEtat(page, 'Rapports — tableau trié');
  });

  test('2.3 — les délais d’un territoire : le filtre par territoire se pose à l’écran', async ({ page }) => {
    await produireLesDelais(page);
    await page.getByLabel('Colonne', { exact: true }).selectOption('territoire');
    await page.getByLabel('Comparaison').selectOption({ label: 'égal à' });
    await page.getByLabel('Valeur', { exact: true }).fill('CN-EST');
    await page.getByRole('button', { name: 'Ajouter le filtre' }).click();
    await expect(lignes(page)).toHaveCount(2);
    for (const ligne of await lignes(page).all()) {
      await expect(ligne).toContainText('CN-EST');
    }
    await expect(page.getByRole('button', { name: 'Retirer le filtre : territoire égal à CN-EST' })).toBeVisible();
    await verifierLEtat(page, 'Rapports — délais d’un territoire');
  });

  test('filtre par colonne, cumule les filtres, les retire, et dit quand plus rien ne correspond', async ({ page }) => {
    await produireLesDelais(page);
    await page.getByLabel('Colonne', { exact: true }).selectOption('intervalle');
    await expect(page.getByLabel('Comparaison')).not.toContainText('au moins');
    await page.getByLabel('Comparaison').selectOption({ label: 'égal à' });
    await page.getByLabel('Valeur', { exact: true }).fill('RECEPTION_ASSIGNATION');
    await page.getByRole('button', { name: 'Ajouter le filtre' }).click();
    await expect(lignes(page)).toHaveCount(2);

    await page.getByLabel('Colonne', { exact: true }).selectOption('demandes');
    await page.getByLabel('Comparaison').selectOption({ label: 'au moins' });
    await page.getByLabel('Valeur', { exact: true }).fill('3');
    await page.getByRole('button', { name: 'Ajouter le filtre' }).click();
    await expect(lignes(page)).toHaveCount(1);
    await expect(lignes(page).first()).toContainText('Aide à domicile');
    await verifierLEtat(page, 'Rapports — filtré');

    await page.getByRole('button', { name: 'Retirer le filtre : demandes au moins 3' }).click();
    await expect(lignes(page)).toHaveCount(2);
    await page.getByLabel('Colonne', { exact: true }).selectOption('service');
    await page.getByLabel('Valeur', { exact: true }).fill('introuvable');
    await page.getByRole('button', { name: 'Ajouter le filtre' }).click();
    await expect(page.getByText('Aucune ligne ne correspond aux filtres.')).toBeVisible();
    await verifierLEtat(page, 'Rapports — aucun résultat après filtre');
  });
});

test.describe('Détail d’un indicateur (critère 11.2)', () => {
  test('ouvre sous le tableau la liste nominative d’une ligne, chaque demande liée à sa fiche', async ({ page }) => {
    await produireLesDelais(page);
    await page.getByRole('button', { name: 'Voir le détail : Soins infirmiers · CN-EST · RECEPTION_ASSIGNATION' })
      .click();

    const titre = page.getByRole('heading', { name: 'Détail — Délais des demandes de services' });
    await expect(titre).toBeVisible();
    await expect(titre).toBeFocused();
    await expect(page.getByRole('link', { name: 'Boucher, Sophie' })).toHaveAttribute('href',
      '/demandes/d0000001-0000-4000-8000-000000000001');
    await expect(page.getByRole('cell', { name: '6.0' })).toBeVisible();
    await verifierLEtat(page, 'Rapports — détail ouvert');

    await page.getByRole('button', { name: 'Fermer le détail' }).click();
    await expect(titre).toHaveCount(0);
  });

  test('un rapport sans détail n’en propose pas', async ({ page }) => {
    await ouvrir(page, 'pilote', '/rapports');
    await page.route('**/api/rapports/parc?**', async (route) => route.fulfill({ json: {
      code: 'parc', titre: 'État du parc d’appareils', description: 'd', colonnes: ['famille', 'nombre'],
      descriptionsColonnes: ['Famille', 'Nombre'], lignes: [['Oxymètre', '4']], debut: '2026-10-20T12:00:00Z',
      fin: '2026-11-19T12:00:00Z', produitA: '2026-11-19T12:00:00Z', vide: false } }));
    await page.getByRole('button', { name: /État du parc/ }).click();
    await expect(page.getByRole('cell', { name: 'Oxymètre' })).toBeVisible();
    await expect(page.getByRole('button', { name: /Voir le détail/ })).toHaveCount(0);
  });
});

test.describe('Vues enregistrées (critère 11.2)', () => {
  test('enregistre la vue courante, la partage, la retrouve et la supprime', async ({ page }) => {
    await produireLesDelais(page);
    const vues = page.getByRole('list', { name: 'Vues enregistrées' });
    await expect(vues).toContainText('Délais de l’établissement');
    await expect(page.getByRole('button', { name: 'Supprimer la vue Délais de l’établissement' })).toHaveCount(0);

    await page.getByRole('columnheader', { name: 'demandes' }).getByRole('button').click();
    await page.getByLabel('Nom de la vue').fill('Assignations par volume');
    await page.getByLabel('Partager avec').selectOption({ label: "Tout l'établissement" });
    await page.getByRole('button', { name: 'Enregistrer cette vue' }).click();
    await expect(vues).toContainText('Assignations par volume');
    await expect(vues).toContainText("tout l'établissement");
    await verifierLEtat(page, 'Rapports — vue enregistrée');

    await page.getByRole('button', { name: 'Ouvrir la vue Délais de l’établissement' }).click();
    await expect(lignes(page)).toHaveCount(2);
    await expect(page.getByRole('columnheader', { name: 'mediane_heures' })).toHaveAttribute('aria-sort', 'descending');
    await expect(page.getByRole('button', { name: '90 jours' })).toHaveAttribute('aria-pressed', 'true');

    await page.getByRole('button', { name: 'Supprimer la vue Assignations par volume' }).click();
    await expect(vues).not.toContainText('Assignations par volume');
  });

  test('propose le partage à ses équipes actives', async ({ page }) => {
    await produireLesDelais(page);
    await expect(page.getByLabel('Partager avec')).toContainText("L'équipe Équipe de télésuivi A");
  });
});

test.describe('Dictionnaire de données (critère 11.3)', () => {
  test('liste les tables, cherche, ouvre une table et offre le téléchargement', async ({ page }) => {
    await ouvrir(page, 'pilote', '/dictionnaire-de-donnees');
    await expect(page.getByRole('heading', { level: 1, name: 'Dictionnaire de données' })).toBeVisible();
    await expect(page.getByRole('link', { name: 'Télécharger le dictionnaire (CSV)' })).toHaveAttribute('href',
      /\/api\/rapports\/dictionnaire-de-donnees\/csv$/);
    await expect(page.getByRole('heading', { name: "Ce que l'export laisse" })).toBeVisible();
    await verifierLEtat(page, 'Dictionnaire de données');

    await page.getByLabel('Chercher une table, une colonne ou un mot').fill('reception');
    const tables = page.getByRole('list', { name: 'Tables décrites' });
    await expect(tables.getByRole('listitem')).toHaveCount(1);
    await tables.getByText('demande_service', { exact: true }).click();
    await expect(page.getByText('Instant de réception de la demande (UTC), premier jalon du critère 2.3.')).toBeVisible();
    await verifierLEtat(page, 'Dictionnaire de données — table ouverte');

    await page.getByLabel('Chercher une table, une colonne ou un mot').fill('zzz');
    await expect(page.getByText('Aucune table ne correspond à « zzz ».')).toBeVisible();
  });
});

test.describe('Dictionnaire des interventions et des services (critère 11.4)', () => {
  test('l’administration définit un service, lui donne un code I-CLSC, refuse un second code en vigueur et ferme le premier',
    async ({ page }) => {
      await ouvrir(page, 'administration', '/dictionnaire-des-interventions');
      await expect(page.getByRole('heading', { level: 2, name: 'Services offerts' })).toBeVisible();
      await expect(page.getByText('À documenter')).toBeVisible();
      await verifierLEtat(page, 'Dictionnaire des interventions');

      await page.getByRole('button', { name: 'Définir Soins infirmiers' }).click();
      await page.getByLabel('Définition', { exact: true }).fill('Soins infirmiers dispensés au domicile de l’usager.');
      await page.getByLabel('Unité de mesure').selectOption({ label: 'Heure de service' });
      await page.getByLabel('Durée normée (minutes)').fill('45');
      await verifierLEtat(page, 'Dictionnaire des interventions — définition ouverte');
      await page.getByRole('button', { name: 'Enregistrer la définition' }).click();
      await expect(page.getByText('Définition de « Soins infirmiers » enregistrée.').first()).toBeVisible();

      await page.getByRole('button', { name: 'Ajouter une correspondance à Soins infirmiers' }).click();
      await page.getByLabel('Nomenclature', { exact: true }).selectOption({ label: 'I-CLSC' });
      await page.getByLabel('Code dans la nomenclature').fill('SI-01');
      await page.getByLabel('Valide du').fill('2026-11-19');
      await verifierLEtat(page, 'Dictionnaire des interventions — correspondance ouverte');
      await page.getByRole('button', { name: 'Ajouter la correspondance' }).click();
      const correspondances = page.getByRole('list', { name: 'Correspondances de Soins infirmiers' });
      await expect(correspondances).toContainText('SI-01');

      await page.getByRole('button', { name: 'Ajouter une correspondance à Soins infirmiers' }).click();
      await page.getByLabel('Nomenclature', { exact: true }).selectOption({ label: 'I-CLSC' });
      await page.getByLabel('Code dans la nomenclature').fill('SI-02');
      await page.getByRole('button', { name: 'Ajouter la correspondance' }).click();
      await expect(page.getByText(/déjà le code « SI-01 »/).first()).toBeVisible();
      await page.getByRole('button', { name: 'Annuler' }).click();

      await page.getByRole('button', { name: 'Fermer la correspondance SI-01 de Soins infirmiers' }).click();
      await expect(correspondances).toContainText('hors vigueur');

      // Ouverte aujourd'hui, elle ne se ferme pas le jour même : le serveur refuserait, l'écran ne l'offre pas.
      await page.getByRole('button', { name: 'Ajouter une correspondance à Soins infirmiers' }).click();
      await page.getByLabel('Nomenclature', { exact: true }).selectOption({ label: 'I-CLSC' });
      await page.getByLabel('Code dans la nomenclature').fill('SI-03');
      await page.getByRole('button', { name: 'Ajouter la correspondance' }).click();
      await expect(correspondances).toContainText('SI-03');
      await expect(page.getByRole('button', { name: 'Fermer la correspondance SI-03 de Soins infirmiers' }))
        .toHaveCount(0);

      // Saisie par erreur, elle se retire le jour même (US-608), et le bon code prend sa place aussitôt.
      await expect(page.getByRole('button', { name: 'Retirer la correspondance SI-01 de Soins infirmiers, saisie par erreur' }))
        .toHaveCount(0);
      await page.getByRole('button', { name: 'Retirer la correspondance SI-03 de Soins infirmiers, saisie par erreur' }).click();
      await expect(page.getByText('Correspondance SI-03 de « Soins infirmiers » retirée').first()).toBeVisible();
      await expect(correspondances.getByRole('listitem').filter({ hasText: 'SI-03' })).toContainText('retirée, saisie par erreur');
      await verifierLEtat(page, 'Dictionnaire des interventions — correspondance retirée');
      await page.getByRole('button', { name: 'Ajouter une correspondance à Soins infirmiers' }).click();
      await page.getByLabel('Nomenclature', { exact: true }).selectOption({ label: 'I-CLSC' });
      await page.getByLabel('Code dans la nomenclature').fill('SI-04');
      await page.getByRole('button', { name: 'Ajouter la correspondance' }).click();
      await expect(correspondances.getByRole('listitem').filter({ hasText: 'SI-04' })).toContainText('en vigueur');
    });

  test('le pilotage le consulte sans pouvoir le modifier, et le télécharge', async ({ page }) => {
    await ouvrir(page, 'pilote', '/dictionnaire-des-interventions');
    await expect(page.getByRole('list', { name: 'Correspondances de Visite à domicile' })).toContainText('VD-01');
    await expect(page.getByRole('button', { name: /^Définir/ })).toHaveCount(0);
    await expect(page.getByRole('link', { name: 'Télécharger le dictionnaire (CSV)' })).toHaveAttribute('href',
      /\/api\/dictionnaire-des-interventions\/csv$/);
    await verifierLEtat(page, 'Dictionnaire des interventions — lecture');
  });
});
