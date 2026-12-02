import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import { simulerLExploitationAutonome } from '../librairie/exploitation-autonome-simulee';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Critère 11.3 du Devis (ADR-0139, US-530) : tableaux de bord graphiques composés par l'établissement.
 * Cas : `e2e/scenarios/tableaux-de-bord.cas.md`; données : `e2e/donnees/tableaux-de-bord.json`.
 *
 * <p>Chaque état — tableau vide, composé, graphiques affichés, erreur, enregistré — est éprouvé : axe-core sans
 * violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement ni recouvrement, cibles d'au moins 24 px, aux quatre
 * largeurs; le contraste des éléments graphiques est calculé dans les deux thèmes.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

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
    await verifierLesCibles(page, `${ecran} — ${nom}`, 24);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

/** Le plus faible contraste (WCAG) entre un élément graphique dessiné et la surface de sa tuile. */
async function contrasteMinimal(page: Page): Promise<number> {
  return page.evaluate(() => {
    const canaux = (couleur: string): number[] => (couleur.match(/[\d.]+/g) ?? []).slice(0, 3).map(Number);
    const luminance = (couleur: string): number => {
      const [r, v, b] = canaux(couleur).map((canal) => {
        const c = canal / 255;
        return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
      });
      return 0.2126 * r! + 0.7152 * v! + 0.0722 * b!;
    };
    const rapport = (a: string, b: string): number => {
      const [claire, sombre] = [luminance(a), luminance(b)].sort((x, y) => y - x);
      return (claire! + 0.05) / (sombre! + 0.05);
    };
    const mesures: number[] = [];
    for (const tuile of document.querySelectorAll<HTMLElement>('.grille .tuile')) {
      const surface = getComputedStyle(tuile).backgroundColor;
      tuile.querySelectorAll<HTMLElement>('.barre__trait').forEach((trait) =>
        mesures.push(rapport(getComputedStyle(trait).backgroundColor, surface)));
      tuile.querySelectorAll<SVGElement>('.lignes__courbe').forEach((courbe) =>
        mesures.push(rapport(getComputedStyle(courbe).stroke, surface)));
      tuile.querySelectorAll<SVGElement>('pattern rect').forEach((fond) =>
        mesures.push(rapport(getComputedStyle(fond).fill, surface)));
    }
    return mesures.length === 0 ? 0 : Math.min(...mesures);
  });
}

async function ouvrir(page: Page): Promise<void> {
  await seConnecter(page, 'pilote');
  await simulerLApi(page);
  await page.goto('/tableaux-de-bord');
  await expect(page.getByRole('heading', { name: 'Tableaux de bord analytiques', level: 1 })).toBeVisible();
}

async function composer(page: Page, type: string, regroupement: string | null, titre: string): Promise<void> {
  await page.getByLabel('Vue analytique').selectOption('demandes');
  await page.getByRole('radio', { name: type }).check();
  if (regroupement) {
    await page.getByLabel('Regrouper par').selectOption(regroupement);
  }
  await page.getByLabel('Titre de la tuile').fill(titre);
}

test.describe('Tableaux de bord graphiques (critère 11.3, US-530)', () => {
  test('le pilote compose quatre graphiques, les rend accessibles, enregistre et partage son tableau', async ({ page }) => {
    test.slow();
    await ouvrir(page);
    await expect(page.getByText('Aucune tuile : composez un graphique, puis ajoutez-le au tableau.')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Ouvrir « Suivi régional »' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Supprimer « Suivi régional »' })).toHaveCount(0);
    await verifierLEtat(page, 'Tableaux de bord — tableau vide');

    await composer(page, 'Barres', 'etat', 'Demandes par état');
    await expect(page.getByRole('button', { name: 'Ajouter au tableau' })).toBeEnabled();
    await verifierLEtat(page, 'Tableaux de bord — tuile composée');

    await page.getByRole('button', { name: 'Ajouter au tableau' }).click();
    const barres = page.getByRole('img', { name: /^Demandes par état : 4 groupe\(s\)/ });
    await expect(barres).toBeVisible();
    await expect(barres).toContainText('(sans valeur)');

    await composer(page, 'Lignes', 'recue_a', 'Délai moyen par mois');
    await expect(page.getByLabel('Découpage')).toHaveValue('MOIS');
    await page.getByLabel('Mesure').selectOption('MOYENNE');
    await page.getByLabel('Colonne mesurée').selectOption('heures_avant_premiere_intervention');
    await page.getByRole('button', { name: 'Ajouter au tableau' }).click();
    await expect(page.getByRole('img', { name: /^Délai moyen par mois : 5 groupe\(s\), de 12,75 à 30,5/ })).toBeVisible();

    await composer(page, 'Anneau (parts d’un tout)', 'service', 'Demandes par service');
    await page.getByRole('button', { name: 'Ajouter au tableau' }).click();
    const anneau = page.getByRole('img', { name: /^Demandes par service : 6 groupe\(s\)/ });
    await expect(anneau).toContainText('Soins de plaie — 14');
    await expect(anneau).toContainText('Autres — 4');

    await composer(page, 'Indicateur (une valeur)', null, 'Demandes reçues');
    await page.getByRole('button', { name: 'Ajouter au tableau' }).click();
    await expect(page.getByRole('img', { name: 'Demandes reçues : 26.' })).toBeVisible();
    await expect(page.locator('.grille .tuile')).toHaveCount(4);
    await verifierLEtat(page, 'Tableaux de bord — graphiques affichés');

    // L'alternative textuelle : le tableau de données s'ouvre au clavier.
    const sommaire = page.locator('.grille .tuile').first().getByText('Tableau des données');
    await sommaire.focus();
    await page.keyboard.press('Enter');
    const donnees = page.getByRole('region', { name: 'Données du graphique « Demandes par état »' });
    await expect(donnees.getByRole('columnheader', { name: 'etat' })).toBeVisible();
    await expect(donnees.getByRole('columnheader', { name: 'Nombre de lignes' })).toBeVisible();
    await expect(donnees.getByRole('rowheader', { name: 'RECUE' })).toBeVisible();
    await verifierLEtat(page, 'Tableaux de bord — tableau de données ouvert');

    // Contraste calculé des éléments graphiques, thème clair puis sombre.
    expect(await contrasteMinimal(page)).toBeGreaterThanOrEqual(3);
    await page.evaluate(() => { document.documentElement.dataset['theme'] = 'sombre'; });
    // Les boutons passent au thème sombre par une transition de 140 ms : on mesure les couleurs d'arrivée.
    await page.evaluate(() => Promise.all(document.getAnimations().map((animation) => animation.finished)));
    expect(await contrasteMinimal(page)).toBeGreaterThanOrEqual(3);
    await verifierLAccessibilite(page, 'Tableaux de bord — thème sombre');
    await page.evaluate(() => { document.documentElement.dataset['theme'] = 'clair'; });

    await page.getByLabel('Nom du tableau').fill('Tableau de suivi');
    await page.getByLabel('Partage').selectOption('ETABLISSEMENT');
    await page.getByRole('button', { name: 'Enregistrer comme nouveau tableau' }).click();
    await expect(page.getByRole('button', { name: 'Ouvrir « Tableau de suivi »' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Mettre à jour « Tableau de suivi »' })).toBeVisible();
    await expect(page.getByText('4 tuile(s) · partagé à l’établissement')).toBeVisible();
    await verifierLEtat(page, 'Tableaux de bord — tableau enregistré');

    await page.getByRole('button', { name: 'Enregistrer comme nouveau tableau' }).click();
    await expect(page.getByRole('region', { name: 'Messages' })).toContainText('déjà un tableau de bord nommé');
    await verifierLEtat(page, 'Tableaux de bord — nom déjà pris');
  });

  test('un graphique que le serveur refuse le dit dans sa tuile', async ({ page }) => {
    await ouvrir(page);
    await composer(page, 'Anneau (parts d’un tout)', 'usager', 'Demandes par usager');
    await page.getByRole('button', { name: 'Afficher l’aperçu' }).click();
    await expect(page.getByRole('alert')).toContainText('Graphique indisponible — Plus de 1000 groupes');
    await verifierLEtat(page, 'Tableaux de bord — erreur');
  });

  test('un tableau partagé par une collègue s’ouvre et se rafraîchit, sans se mettre à jour', async ({ page }) => {
    await ouvrir(page);
    await page.getByRole('button', { name: 'Ouvrir « Suivi régional »' }).click();
    await expect(page.getByRole('heading', { name: 'Suivi régional', level: 2 })).toBeVisible();
    await expect(page.locator('.grille .tuile')).toHaveCount(2);
    await page.getByRole('button', { name: 'Rafraîchir le tableau' }).click();
    await expect(page.getByRole('img', { name: 'Demandes reçues : 26.' })).toBeVisible();
    await expect(page.getByRole('button', { name: /^Mettre à jour/ })).toHaveCount(0);
    await verifierLEtat(page, 'Tableaux de bord — tableau partagé ouvert');
  });

  test('des tableaux de bord que l’établissement n’a pas activés le disent', async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await simulerLExploitationAutonome(page, { constructeurInactif: true });
    await page.goto('/tableaux-de-bord');
    await expect(page.getByText('Tableaux de bord non activés')).toBeVisible();
    await expect(page.getByText(/constructeurDeRapports/).first()).toBeVisible();
    await verifierLEtat(page, 'Tableaux de bord — non activés');
  });
});
